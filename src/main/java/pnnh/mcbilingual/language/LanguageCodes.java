package pnnh.mcbilingual.language;

import java.util.List;

/**
 * The only language pair this stage understands for primary display and cycling.
 * {@link #ZH_TW} is only a fallback layer when injecting Simplified Chinese.
 */
public final class LanguageCodes {
    public static final String ZH_CN = "zh_cn";
    public static final String ZH_TW = "zh_tw";
    public static final String EN_US = "en_us";

    /**
     * Load order for the Simplified Chinese table used by the language hotkey.
     * Earlier codes are fallbacks; later codes override — so lookup is zh_cn → zh_tw → en_us.
     */
    public static final List<String> CHINESE_INJECT_LOAD_ORDER = List.of(EN_US, ZH_TW, ZH_CN);

    private LanguageCodes() {
    }

    public static boolean isChinese(String code) {
        return ZH_CN.equalsIgnoreCase(code);
    }

    public static boolean isEnglish(String code) {
        return EN_US.equalsIgnoreCase(code);
    }
}
