package pnnh.mcbilingual.integration.mcfloatingbackpack;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import net.minecraft.world.item.ItemStack;

import pnnh.mcbilingual.compat.CompatConfig;
import pnnh.mcbilingual.compat.CompatGate;
import pnnh.mcbilingual.compat.IntegrationGuard;
import pnnh.mcbilingual.diagnostics.LoadReport;
import pnnh.mcbilingual.search.ItemSearchIndex;
import pnnh.mcfloatingbackpack.api.BackpackSearchApi;
import pnnh.mcfloatingbackpack.api.SearchTermsProvider;

/**
 * The only class that touches MCFloatingBackpack types. It is loaded only after
 * {@link BackpackSearchEntry} has seen the mod in the mod list.
 */
final class BackpackSearchCompat {
    private static final SearchTermsProvider PROVIDER = BackpackSearchCompat::termsFor;
    private static final AtomicBoolean LISTENING = new AtomicBoolean();
    private static volatile boolean lastEnabled;

    private BackpackSearchCompat() {
    }

    static void register() {
        int version = BackpackSearchApi.apiVersion();
        if (!BackpackSearchTerms.apiSupported(version)) {
            LoadReport.integrationSkipped(
                    BackpackSearchTerms.INTEGRATION_ID,
                    "search API version " + version + " is older than " + BackpackSearchTerms.MIN_API_VERSION);
            return;
        }
        lastEnabled = enabled();
        BackpackSearchApi.registerSearchTermsProvider(BackpackSearchTerms.REGISTRANT_ID, PROVIDER);
        if (LISTENING.compareAndSet(false, true)) {
            CompatConfig.addAppliedListener(BackpackSearchCompat::onConfigApplied);
        }
    }

    private static boolean enabled() {
        return CompatGate.dedicatedEnabled(BackpackSearchTerms.INTEGRATION_ID);
    }

    private static Collection<String> termsFor(ItemStack stack) {
        try {
            if (!enabled()) {
                return List.of();
            }
            return BackpackSearchTerms.termsFor(true, ItemSearchIndex.terms(stack.getItem().getDescriptionId()));
        } catch (Exception | LinkageError error) {
            IntegrationGuard.fail(BackpackSearchTerms.INTEGRATION_ID, error);
            return List.of();
        }
    }

    /** The backpack caches answers per item, so a state change needs a fresh registration. */
    private static void onConfigApplied() {
        try {
            if (IntegrationGuard.failed(BackpackSearchTerms.INTEGRATION_ID)) {
                return;
            }
            boolean now = enabled();
            if (BackpackSearchTerms.stateChanged(lastEnabled, now)) {
                lastEnabled = now;
                BackpackSearchApi.registerSearchTermsProvider(BackpackSearchTerms.REGISTRANT_ID, PROVIDER);
            }
        } catch (Exception | LinkageError error) {
            IntegrationGuard.fail(BackpackSearchTerms.INTEGRATION_ID, error);
        }
    }
}
