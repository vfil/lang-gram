package com.langgram.check;

import java.util.List;

/** Mirrors LanguageTool's real {@code /check} response shape (see ADR 0002). */
public record CheckResponse(Software software, LanguageInfo language, List<Match> matches) {

    public record Software(String name, String version, String buildDate, int apiVersion, boolean premium) {
    }

    public record LanguageInfo(String name, String code, DetectedLanguageInfo detectedLanguage) {
    }

    public record DetectedLanguageInfo(String name, String code) {
    }

    public record Match(
            String message,
            String shortMessage,
            int offset,
            int length,
            List<Replacement> replacements,
            Context context,
            String sentence,
            RuleInfo rule) {
    }

    public record Replacement(String value) {
    }

    public record Context(String text, int offset, int length) {
    }

    public record RuleInfo(
            String id,
            String subId,
            String description,
            List<UrlInfo> urls,
            String issueType,
            CategoryInfo category) {
    }

    public record UrlInfo(String value) {
    }

    public record CategoryInfo(String id, String name) {
    }
}
