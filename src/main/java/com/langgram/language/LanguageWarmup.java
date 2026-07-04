package com.langgram.language;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

import org.languagetool.JLanguageTool;
import org.languagetool.Language;
import org.languagetool.Languages;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Eagerly loads each supported language's dictionaries/rules at startup by running a
 * throwaway check, instead of paying that cost on an unlucky user's first request.
 * {@link LanguageWarmupHealthIndicator} gates readiness on this having completed.
 */
@Component
public class LanguageWarmup implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LanguageWarmup.class);

    private final AtomicBoolean ready = new AtomicBoolean(false);

    @Override
    public void run(ApplicationArguments args) throws IOException {
        long start = System.currentTimeMillis();
        for (String shortCode : SupportedLanguages.SHORT_CODES) {
            Language language = Languages.getLanguageForShortCode(shortCode);
            new JLanguageTool(language).check("Warm-up.");
            log.info("Warmed up language '{}'", shortCode);
        }
        ready.set(true);
        log.info("Language warm-up complete for {} in {} ms", SupportedLanguages.SHORT_CODES,
                System.currentTimeMillis() - start);
    }

    public boolean isReady() {
        return ready.get();
    }
}
