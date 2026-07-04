package com.langgram.language;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

@Component("languageWarmupHealth")
public class LanguageWarmupHealthIndicator implements HealthIndicator {

    private final LanguageWarmup languageWarmup;

    public LanguageWarmupHealthIndicator(LanguageWarmup languageWarmup) {
        this.languageWarmup = languageWarmup;
    }

    @Override
    public Health health() {
        if (languageWarmup.isReady()) {
            return Health.up().withDetail("languages", SupportedLanguages.SHORT_CODES).build();
        }
        return Health.down().withDetail("reason", "language warm-up not complete yet").build();
    }
}
