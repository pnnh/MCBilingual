package pnnh.mcbilingual.language;

import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

import pnnh.mcbilingual.freeze.SentenceResolver;
import pnnh.mcbilingual.freeze.SentenceResolver.Node;
import pnnh.mcbilingual.search.FluidSearchIndex;
import pnnh.mcbilingual.search.ItemSearchIndex;
import pnnh.mcbilingual.tooltip.SecondaryNameLine;
import pnnh.mcbilingual.tooltip.SecondaryNamePolicy;

/**
 * Holds pure zh_cn / en_us tables for bilingual secondary lines, plus a separate
 * Simplified Chinese table with zh_tw then en_us fallback for hotkey injection.
 * Reading these tables does not change the game's selected language by itself.
 */
public final class LanguageTexts extends SimplePreparableReloadListener<LanguageTexts.Loaded> {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final LanguageTexts INSTANCE = new LanguageTexts();
    private static final String APPLE_KEY = "item.minecraft.apple";

    private volatile boolean ready;
    private volatile ClientLanguage chinese;
    private volatile ClientLanguage english;
    private volatile ClientLanguage chineseForInject;

    private LanguageTexts() {
    }

    public static LanguageTexts get() {
        return INSTANCE;
    }

    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(INSTANCE);
    }

    public boolean ready() {
        return ready;
    }

    /**
     * Pure table for {@code zh_cn} or {@code en_us} (no cross-language fallback).
     * Used by secondary lines, search, and {@link #hasUsableText}. Null before ready,
     * for any other code, or when that language failed to load.
     */
    public ClientLanguage clientLanguage(String languageCode) {
        if (!ready) {
            return null;
        }
        return table(languageCode);
    }

    /**
     * Table to install as the live game language on hotkey switch.
     * {@code zh_cn} uses Simplified with Traditional then English fallback;
     * {@code en_us} uses the pure English table.
     */
    public ClientLanguage clientLanguageForInject(String languageCode) {
        if (!ready) {
            return null;
        }
        if (LanguageCodes.isChinese(languageCode)) {
            return chineseForInject != null ? chineseForInject : chinese;
        }
        if (LanguageCodes.isEnglish(languageCode)) {
            return english;
        }
        return null;
    }

    public boolean hasUsableText(String languageCode) {
        ClientLanguage language = clientLanguage(languageCode);
        return language != null && !language.getLanguageData().isEmpty();
    }

    public String currentLanguage() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.options == null) {
            return "";
        }
        return minecraft.options.languageCode;
    }

    /**
     * Returns the trimmed translation, or empty when the key is absent.
     * A value equal to the key is treated as missing so the raw key is never shown.
     * Component-valued language entries are flattened the same way the freeze lookup does.
     */
    public Optional<String> translation(String languageCode, String key) {
        if (!ready || key == null || key.isBlank()) {
            return Optional.empty();
        }
        ClientLanguage language = table(languageCode);
        if (language == null) {
            return Optional.empty();
        }
        String value = language.getOrDefault(key, null);
        if (value != null && !value.isBlank() && !value.equals(key)) {
            return Optional.of(value.strip());
        }
        Component component = language.getComponent(key);
        if (component == null) {
            return Optional.empty();
        }
        String fromComponent = component.getString();
        if (fromComponent == null || fromComponent.isBlank() || fromComponent.equals(key)) {
            return Optional.empty();
        }
        return Optional.of(fromComponent.strip());
    }

    public List<SecondaryNameLine> secondaryLines(String title, String translationKey) {
        if (!ready || translationKey == null || translationKey.isBlank()) {
            return List.of();
        }
        return SecondaryNamePolicy.lines(
                title,
                currentLanguage(),
                translationKey,
                translation(LanguageCodes.ZH_CN, translationKey).orElse(null),
                translation(LanguageCodes.EN_US, translationKey).orElse(null));
    }

    /**
     * Tries each candidate key until one yields a secondary line. Earlier keys win
     * so title-component keys beat a bare {@code Item#getDescriptionId()}.
     */
    public List<SecondaryNameLine> secondaryLines(String title, List<String> translationKeys) {
        if (!ready || translationKeys == null || translationKeys.isEmpty()) {
            return List.of();
        }
        for (String translationKey : translationKeys) {
            List<SecondaryNameLine> lines = secondaryLines(title, translationKey);
            if (!lines.isEmpty()) {
                return lines;
            }
        }
        return List.of();
    }

    /**
     * Prefer expanding {@code title}'s {@code %s} args into the other language (Jade spawner,
     * etc.), then fall back to key-only lookup.
     */
    public List<SecondaryNameLine> secondaryLines(Component title, List<String> translationKeys) {
        if (!ready) {
            return List.of();
        }
        String titleText = title == null ? "" : title.getString();
        List<SecondaryNameLine> fromComponent = secondaryLinesFromComponent(title, titleText);
        if (!fromComponent.isEmpty()) {
            return fromComponent;
        }
        return secondaryLines(titleText, translationKeys);
    }

    private List<SecondaryNameLine> secondaryLinesFromComponent(Component title, String titleText) {
        if (title == null) {
            return List.of();
        }
        String other = SentenceResolver.counterpartLanguage(currentLanguage());
        if (other == null) {
            return List.of();
        }
        ClientLanguage table = table(other);
        if (table == null) {
            return List.of();
        }
        Node node = ComponentNodes.from(title, table);
        Optional<String> formatted = SentenceResolver.tryExpand(node, key -> translation(other, key));
        if (formatted.isEmpty()) {
            return List.of();
        }
        String chinese = LanguageCodes.isChinese(other) ? formatted.get() : null;
        String english = LanguageCodes.isEnglish(other) ? formatted.get() : null;
        return SecondaryNamePolicy.lines(
                titleText,
                currentLanguage(),
                "mcbilingual.formatted_name",
                chinese,
                english);
    }

    @Override
    protected Loaded prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        return new Loaded(
                load(resourceManager, LanguageCodes.ZH_CN),
                load(resourceManager, LanguageCodes.EN_US),
                loadMerged(resourceManager, LanguageCodes.CHINESE_INJECT_LOAD_ORDER));
    }

    @Override
    protected void apply(Loaded loaded, ResourceManager resourceManager, ProfilerFiller profiler) {
        chinese = loaded.chinese();
        english = loaded.english();
        chineseForInject = loaded.chineseForInject();
        ready = true;
        LOGGER.info(
                "Language tables ready: zh_cn apple='{}', en_us apple='{}', zh_inject entries={}",
                translation(LanguageCodes.ZH_CN, APPLE_KEY).orElse("-"),
                translation(LanguageCodes.EN_US, APPLE_KEY).orElse("-"),
                chineseForInject == null ? 0 : chineseForInject.getLanguageData().size());
        try {
            ItemSearchIndex.rebuild();
            FluidSearchIndex.rebuild();
        } catch (RuntimeException | LinkageError exception) {
            LOGGER.error("Could not build search terms", exception);
        }
    }

    private ClientLanguage table(String languageCode) {
        if (LanguageCodes.isChinese(languageCode)) {
            return chinese;
        }
        if (LanguageCodes.isEnglish(languageCode)) {
            return english;
        }
        return null;
    }

    private static ClientLanguage load(ResourceManager resourceManager, String code) {
        return loadMerged(resourceManager, List.of(code));
    }

    private static ClientLanguage loadMerged(ResourceManager resourceManager, List<String> codes) {
        try {
            return ClientLanguage.loadFrom(resourceManager, codes, false);
        } catch (RuntimeException exception) {
            LOGGER.error("Could not load language stack {}", codes, exception);
            return null;
        }
    }

    public record Loaded(ClientLanguage chinese, ClientLanguage english, ClientLanguage chineseForInject) {
    }
}
