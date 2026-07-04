package com.langgram.language;

import java.util.List;

import org.languagetool.Languages;
import org.springframework.stereotype.Component;

/** Lists the languages actually available on the classpath, restricted to {@link SupportedLanguages}. */
@Component
public class LanguageCatalog {

    public List<LanguageSummary> list() {
        return Languages.get().stream()
                .filter(language -> SupportedLanguages.SHORT_CODES.contains(language.getShortCode()))
                .map(language -> new LanguageSummary(
                        language.getName(),
                        language.getShortCode(),
                        language.getShortCodeWithCountryAndVariant()))
                .toList();
    }
}
