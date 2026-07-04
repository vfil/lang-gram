package com.langgram.check;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.languagetool.JLanguageTool;
import org.languagetool.Language;
import org.languagetool.LtBuildInfo;
import org.languagetool.rules.Category;
import org.languagetool.rules.CategoryId;
import org.languagetool.rules.Rule;
import org.languagetool.rules.RuleMatch;
import org.springframework.stereotype.Service;

import com.langgram.language.LanguageResolver;
import com.langgram.language.ResolvedLanguage;

/**
 * Runs a {@link CheckRequest} through an in-process {@link JLanguageTool}. A fresh
 * JLanguageTool is built per request (see ADR 0001) rather than pooled, since a single
 * instance isn't safe for concurrent use across threads.
 */
@Service
public class TextCheckService {

    private static final int CONTEXT_RADIUS = 40;

    private final LanguageResolver languageResolver;

    public TextCheckService(LanguageResolver languageResolver) {
        this.languageResolver = languageResolver;
    }

    public CheckResponse check(CheckRequest request) {
        ResolvedLanguage resolvedLanguage = languageResolver.resolve(
                request.language(), request.preferredVariants(), request.text());
        Language motherTongue = request.motherTongue() == null || request.motherTongue().isBlank()
                ? null
                : languageResolver.resolveExplicit(request.motherTongue());

        JLanguageTool tool = motherTongue != null
                ? new JLanguageTool(resolvedLanguage.used(), motherTongue)
                : new JLanguageTool(resolvedLanguage.used());

        configureRules(tool, request);

        List<RuleMatch> ruleMatches;
        try {
            ruleMatches = tool.check(request.text(), toLevel(request.level()));
        } catch (IOException e) {
            throw new IllegalStateException("LanguageTool failed to check the given text", e);
        }

        return new CheckResponse(
                software(),
                languageInfo(resolvedLanguage),
                ruleMatches.stream().map(match -> toMatch(match, request.text())).toList());
    }

    private void configureRules(JLanguageTool tool, CheckRequest request) {
        orEmpty(request.disabledRules()).forEach(tool::disableRule);
        orEmpty(request.disabledCategories()).forEach(id -> tool.disableCategory(new CategoryId(id)));
        orEmpty(request.enabledRules()).forEach(tool::enableRule);
        orEmpty(request.enabledCategories()).forEach(id -> tool.enableRuleCategory(new CategoryId(id)));

        if (Boolean.TRUE.equals(request.enabledOnly())) {
            Set<String> enabledRuleIds = new HashSet<>(orEmpty(request.enabledRules()));
            Set<CategoryId> enabledCategoryIds = new HashSet<>();
            orEmpty(request.enabledCategories()).forEach(id -> enabledCategoryIds.add(new CategoryId(id)));

            for (Rule rule : tool.getAllRules()) {
                boolean keep = enabledRuleIds.contains(rule.getId())
                        || (rule.getCategory() != null && enabledCategoryIds.contains(rule.getCategory().getId()));
                if (!keep) {
                    tool.disableRule(rule.getId());
                }
            }
        }
    }

    private static List<String> orEmpty(List<String> values) {
        return values == null ? List.of() : values;
    }

    private static JLanguageTool.Level toLevel(CheckLevel level) {
        return level == CheckLevel.PICKY ? JLanguageTool.Level.PICKY : JLanguageTool.Level.DEFAULT;
    }

    private static CheckResponse.Software software() {
        return new CheckResponse.Software(
                "LanguageTool", LtBuildInfo.OS.getVersion(), LtBuildInfo.OS.getBuildDate(), 1, false);
    }

    private static CheckResponse.LanguageInfo languageInfo(ResolvedLanguage resolvedLanguage) {
        Language used = resolvedLanguage.used();
        Language detected = resolvedLanguage.detected();
        return new CheckResponse.LanguageInfo(
                used.getName(),
                used.getShortCodeWithCountryAndVariant(),
                new CheckResponse.DetectedLanguageInfo(detected.getName(), detected.getShortCodeWithCountryAndVariant()));
    }

    private static CheckResponse.Match toMatch(RuleMatch ruleMatch, String text) {
        Rule rule = ruleMatch.getRule();
        Category category = rule.getCategory();

        List<CheckResponse.Replacement> replacements = ruleMatch.getSuggestedReplacements().stream()
                .map(CheckResponse.Replacement::new)
                .toList();
        List<CheckResponse.UrlInfo> urls = rule.getUrl() == null
                ? List.of()
                : List.of(new CheckResponse.UrlInfo(rule.getUrl().toString()));
        CheckResponse.CategoryInfo categoryInfo = category == null
                ? null
                : new CheckResponse.CategoryInfo(category.getId().toString(), category.getName());
        CheckResponse.RuleInfo ruleInfo = new CheckResponse.RuleInfo(
                rule.getId(),
                rule.getSubId(),
                rule.getDescription(),
                urls,
                rule.getLocQualityIssueType() == null ? null : rule.getLocQualityIssueType().toString(),
                categoryInfo);

        int fromPos = ruleMatch.getFromPos();
        int toPos = ruleMatch.getToPos();
        String sentence = ruleMatch.getSentence() == null ? null : ruleMatch.getSentence().getText().trim();

        return new CheckResponse.Match(
                ruleMatch.getMessage(),
                ruleMatch.getShortMessage(),
                fromPos,
                toPos - fromPos,
                replacements,
                buildContext(fromPos, toPos, text),
                sentence,
                ruleInfo);
    }

    private static CheckResponse.Context buildContext(int fromPos, int toPos, String text) {
        int start = Math.max(0, fromPos - CONTEXT_RADIUS);
        int end = Math.min(text.length(), toPos + CONTEXT_RADIUS);
        return new CheckResponse.Context(text.substring(start, end), fromPos - start, toPos - fromPos);
    }
}
