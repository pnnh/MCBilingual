package pnnh.mcbilingual.integration.mcfloatingbackpack;

import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import pnnh.mcbilingual.compat.IntegrationGuard;

/**
 * Entry point for the MCFloatingBackpack search integration. It names no
 * MCFloatingBackpack type, so it is safe to load when that mod is absent.
 */
public final class BackpackSearchEntry {
    private BackpackSearchEntry() {
    }

    public static void onClientSetup(FMLClientSetupEvent event) {
        try {
            if (!ModList.get().isLoaded(BackpackSearchTerms.INTEGRATION_ID)) {
                return;
            }
            BackpackSearchCompat.register();
        } catch (Exception | LinkageError error) {
            IntegrationGuard.fail(BackpackSearchTerms.INTEGRATION_ID, error);
        }
    }
}
