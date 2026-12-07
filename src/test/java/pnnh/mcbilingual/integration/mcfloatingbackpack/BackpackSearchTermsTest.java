package pnnh.mcbilingual.integration.mcfloatingbackpack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import pnnh.mcbilingual.compat.CompatGate;
import pnnh.mcbilingual.compat.CompatList;
import pnnh.mcbilingual.compat.CompatMode;
import pnnh.mcbilingual.search.ItemSearchTerms;

class BackpackSearchTermsTest {
    // Pinyin is the index's first reading per character, so 镐 gives "hao", not "gao".
    private static final String[][] COMMON_ITEMS = {
        {"钻石镐", "Diamond Pickaxe", "zuanshihao", "zsh"},
        {"金苹果", "Golden Apple", "jinpingguo", "jpg"},
        {"橡木原木", "Oak Log", "xiangmuyuanmu", "xmym"},
        {"圆石", "Cobblestone", "yuanshi", "ys"},
        {"面包", "Bread", "mianbao", "mb"},
        {"铁锭", "Iron Ingot", "tieding", "td"},
        {"红石", "Redstone", "hongshi", "hs"},
        {"青金石", "Lapis Lazuli", "qingjinshi", "qjs"},
        {"鞘翅", "Elytra", "qiaochi", "qc"},
        {"下界合金锭", "Netherite Ingot", "xiajiehejinding", "xjhjd"},
    };

    @Test
    void indexedTermsCoverFourWritingsForCommonItems() {
        for (String[] item : COMMON_ITEMS) {
            List<String> indexed = ItemSearchTerms.queries(item[0], item[1]);
            List<String> provided = BackpackSearchTerms.termsFor(true, indexed);

            assertTrue(provided.contains(item[0]), item[0]);
            assertTrue(provided.contains(item[1].toLowerCase()), item[1]);
            assertTrue(provided.contains(item[2]), item[2]);
            assertTrue(provided.contains(item[3]), item[3]);
        }
    }

    @Test
    void termsAreLowercaseAndNotDuplicated() {
        List<String> terms = ItemSearchTerms.queries("钻石镐", "Diamond Pickaxe");

        assertEquals(terms.stream().distinct().toList(), terms);
        assertEquals(terms.stream().map(String::toLowerCase).toList(), terms);
        assertTrue(terms.size() <= 4);
    }

    @Test
    void multiWordEnglishNameKeepsItsSpaceAndIsNotSplit() {
        List<String> terms = ItemSearchTerms.queries("钻石镐", "Diamond Pickaxe");

        assertTrue(terms.contains("diamond pickaxe"));
        assertFalse(terms.contains("diamond"));
        assertFalse(terms.contains("pickaxe"));
    }

    @Test
    void englishOnlyItemHasNoPinyin() {
        assertEquals(List.of("unknown item"), ItemSearchTerms.queries(null, "Unknown Item"));
    }

    @Test
    void enabledReturnsTheIndexedListItself() {
        List<String> indexed = List.of("钻石镐", "diamond pickaxe", "zuanshigao", "zsg");

        assertSame(indexed, BackpackSearchTerms.termsFor(true, indexed));
    }

    @Test
    void missingIndexedTermsGiveAnEmptyList() {
        assertEquals(List.of(), BackpackSearchTerms.termsFor(true, null));
        assertEquals(List.of(), BackpackSearchTerms.termsFor(true, List.of()));
    }

    @Test
    void disabledGivesAnEmptyList() {
        assertEquals(List.of(), BackpackSearchTerms.termsFor(false, List.of("zsg")));
    }

    @Test
    void apiVersionBranch() {
        assertFalse(BackpackSearchTerms.apiSupported(Integer.MIN_VALUE));
        assertFalse(BackpackSearchTerms.apiSupported(-1));
        assertFalse(BackpackSearchTerms.apiSupported(0));
        assertTrue(BackpackSearchTerms.apiSupported(1));
        assertTrue(BackpackSearchTerms.apiSupported(2));
    }

    @Test
    void gateIsOpenOnlyForFullWithoutFailureOrRival() {
        assertTrue(CompatGate.dedicatedEnabled(CompatMode.FULL, false, false));
        assertFalse(CompatGate.dedicatedEnabled(CompatMode.GENERIC, false, false));
        assertFalse(CompatGate.dedicatedEnabled(CompatMode.OFF, false, false));
        assertFalse(CompatGate.dedicatedEnabled(CompatMode.FULL, true, false));
        assertFalse(CompatGate.dedicatedEnabled(CompatMode.FULL, false, true));
    }

    @Test
    void gateDecidesWhatTheProviderReturns() {
        List<String> indexed = List.of("zsg");

        assertEquals(indexed, BackpackSearchTerms.termsFor(
                CompatGate.dedicatedEnabled(CompatMode.FULL, false, false), indexed));
        assertEquals(List.of(), BackpackSearchTerms.termsFor(
                CompatGate.dedicatedEnabled(CompatMode.GENERIC, false, false), indexed));
        assertEquals(List.of(), BackpackSearchTerms.termsFor(
                CompatGate.dedicatedEnabled(CompatMode.FULL, true, false), indexed));
    }

    @Test
    void stateChangeIsDetectedInBothDirections() {
        assertTrue(BackpackSearchTerms.stateChanged(false, true));
        assertTrue(BackpackSearchTerms.stateChanged(true, false));
        assertFalse(BackpackSearchTerms.stateChanged(true, true));
        assertFalse(BackpackSearchTerms.stateChanged(false, false));
    }

    @Test
    void integrationIdIsListedPerModAndLeavesOthersAlone() {
        Map<String, CompatMode> modes = CompatList.parse(List.of("mcfloatingbackpack=Generic")).modes();

        assertEquals(CompatMode.GENERIC, CompatList.modeOf(modes, BackpackSearchTerms.INTEGRATION_ID));
        assertEquals(CompatMode.FULL, CompatList.modeOf(modes, "jei"));
        assertEquals(CompatMode.FULL, CompatList.modeOf(modes, "jade"));
        assertEquals(CompatMode.FULL, CompatList.modeOf(modes, "ae2"));
        assertEquals(CompatMode.FULL, CompatList.modeOf(modes, "integratedterminals"));
        assertEquals(CompatMode.FULL, CompatList.modeOf(Map.of(), BackpackSearchTerms.INTEGRATION_ID));
        assertEquals(CompatMode.OFF, CompatList.modeOf(
                CompatList.parse(List.of("mcfloatingbackpack=Off")).modes(), BackpackSearchTerms.INTEGRATION_ID));
    }
}
