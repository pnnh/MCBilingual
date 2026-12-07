package pnnh.mcbilingual.integration.mcfloatingbackpack;

import java.util.List;

/**
 * Pure decisions for the MCFloatingBackpack integration.
 * No Minecraft or MCFloatingBackpack types, so tests can load it directly.
 */
public final class BackpackSearchTerms {
    /** The id used in {@code compatModes}, {@code IntegrationGuard} and logs. */
    public static final String INTEGRATION_ID = "mcfloatingbackpack";
    /** The mod id this mod registers under. MCFloatingBackpack's own config uses it. */
    public static final String REGISTRANT_ID = "mcbilingual";
    public static final int MIN_API_VERSION = 1;

    private BackpackSearchTerms() {
    }

    public static boolean apiSupported(int version) {
        return version >= MIN_API_VERSION;
    }

    /** Returns {@code indexed} untouched when enabled, so no copy is made per call. */
    public static List<String> termsFor(boolean enabled, List<String> indexed) {
        if (!enabled || indexed == null) {
            return List.of();
        }
        return indexed;
    }

    public static boolean stateChanged(boolean lastEnabled, boolean nowEnabled) {
        return lastEnabled != nowEnabled;
    }
}
