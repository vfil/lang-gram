package com.langgram.language;

import java.util.Set;

/**
 * The only language families this service embeds LanguageTool modules for.
 * Any language code outside this set is rejected, even though LanguageTool
 * itself may know how to resolve it once other language modules are added.
 */
public final class SupportedLanguages {

    public static final Set<String> SHORT_CODES = Set.of("en", "de", "fr");

    private SupportedLanguages() {
    }
}
