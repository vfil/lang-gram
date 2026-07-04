package com.langgram.language;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LanguageController {

    private final LanguageCatalog languageCatalog;

    public LanguageController(LanguageCatalog languageCatalog) {
        this.languageCatalog = languageCatalog;
    }

    @GetMapping("/api/v1/languages")
    public List<LanguageSummary> languages() {
        return languageCatalog.list();
    }
}
