package pnnh.mcbilingual.language;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import pnnh.mcbilingual.switchlang.LanguageCycle;

class LanguageInjectFallbackTest {
    @Test
    void chineseInjectLoadOrderIsEnglishThenTraditionalThenSimplified() {
        assertEquals(
                java.util.List.of(LanguageCodes.EN_US, LanguageCodes.ZH_TW, LanguageCodes.ZH_CN),
                LanguageCodes.CHINESE_INJECT_LOAD_ORDER);
    }

    @Test
    void languageCycleNeverSelectsTraditionalChinese() {
        String code = LanguageCodes.ZH_CN;
        for (int i = 0; i < 20; i++) {
            code = LanguageCycle.next(code);
            assertFalse(LanguageCodes.ZH_TW.equalsIgnoreCase(code));
            assertTrue(
                    LanguageCodes.isChinese(code) || LanguageCodes.isEnglish(code),
                    "cycle left the zh_cn/en_us pair: " + code);
        }
    }

    @Test
    void isChineseDoesNotTreatTraditionalAsPrimaryChinese() {
        assertTrue(LanguageCodes.isChinese(LanguageCodes.ZH_CN));
        assertFalse(LanguageCodes.isChinese(LanguageCodes.ZH_TW));
    }
}
