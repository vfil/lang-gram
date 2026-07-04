package com.langgram.language;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.languagetool.Language;
import org.languagetool.Languages;
import org.languagetool.rules.spelling.SpellingCheckRule;
import org.springframework.stereotype.Component;

/**
 * Resolves the {@code language} field of a check request (an explicit code or "auto")
 * into a concrete LanguageTool {@link Language}, restricted to {@link SupportedLanguages}.
 *
 * <p>Auto-detection deliberately does not use LanguageTool's own {@code LanguageIdentifier}:
 * that class's static initializer unconditionally resolves Spanish/Catalan/Portuguese
 * language codes (see {@code CommonWordsDetector}), which throws {@link IllegalArgumentException}
 * unless those language modules are also on the classpath. Rather than embed three unused
 * language modules just to satisfy that, we detect among only en/de/fr ourselves using each
 * language's own spelling dictionary: the language whose dictionary recognizes the most words
 * in the text wins.
 */
@Component
public class LanguageResolver {

    private static final String AUTO = "auto";
    private static final Pattern WORD_SPLIT = Pattern.compile("[^\\p{L}'-]+");
    private static final int MAX_WORDS_FOR_DETECTION = 200;

    public ResolvedLanguage resolve(String languageCode, List<String> preferredVariants, String text) {
        if (AUTO.equalsIgnoreCase(languageCode)) {
            return autoDetect(text, preferredVariants);
        }
        Language language = resolveExplicit(languageCode);
        return new ResolvedLanguage(language, language);
    }

    /** Resolves a standalone language code (e.g. {@code motherTongue}), with no "auto" support. */
    public Language resolveExplicit(String code) {
        Language language = tryResolve(code);
        if (language == null) {
            throw new UnsupportedLanguageException("Unknown language code '" + code + "'");
        }
        return requireSupportedFamily(language);
    }

    private ResolvedLanguage autoDetect(String text, List<String> preferredVariants) {
        Language detected = detectAmongSupported(text);
        if (detected == null) {
            throw new UnsupportedLanguageException(
                    "Could not auto-detect the language of the given text among the supported languages: "
                            + SupportedLanguages.SHORT_CODES);
        }
        if (preferredVariants != null) {
            for (String variant : preferredVariants) {
                Language candidate = tryResolve(variant);
                if (candidate != null && candidate.getShortCode().equals(detected.getShortCode())) {
                    return new ResolvedLanguage(candidate, detected);
                }
            }
        }
        return new ResolvedLanguage(detected, detected);
    }

    private Language detectAmongSupported(String text) {
        List<String> words = WORD_SPLIT.splitAsStream(text.toLowerCase(Locale.ROOT))
                .filter(word -> !word.isBlank())
                .limit(MAX_WORDS_FOR_DETECTION)
                .toList();
        if (words.isEmpty()) {
            return null;
        }

        Language best = null;
        int bestKnownWordCount = -1;
        for (String shortCode : SupportedLanguages.SHORT_CODES) {
            Language candidate = Languages.getLanguageForShortCode(shortCode);
            int knownWordCount = countKnownWords(candidate, words);
            if (knownWordCount > bestKnownWordCount) {
                bestKnownWordCount = knownWordCount;
                best = candidate;
            }
        }
        return bestKnownWordCount > 0 ? best : null;
    }

    private int countKnownWords(Language language, List<String> words) {
        SpellingCheckRule spellingRule = language.getDefaultSpellingRule();
        if (spellingRule == null) {
            return 0;
        }
        int known = 0;
        for (String word : words) {
            try {
                if (!spellingRule.isMisspelled(word)) {
                    known++;
                }
            } catch (IOException e) {
                // Treat as unknown; a handful of lookup failures shouldn't derail detection.
            }
        }
        return known;
    }

    private Language tryResolve(String code) {
        try {
            return Languages.getLanguageForShortCode(code);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private Language requireSupportedFamily(Language language) {
        if (!SupportedLanguages.SHORT_CODES.contains(language.getShortCode())) {
            throw new UnsupportedLanguageException(
                    "Language '" + language.getShortCode() + "' is not supported. Supported languages: "
                            + SupportedLanguages.SHORT_CODES);
        }
        return language;
    }
}
