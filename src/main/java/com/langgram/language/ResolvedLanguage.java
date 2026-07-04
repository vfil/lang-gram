package com.langgram.language;

import org.languagetool.Language;

/**
 * The outcome of resolving a check request's language: the {@link Language} actually used to
 * check the text, and the {@link Language} that was detected (equal to {@code used} unless
 * {@code language=auto} was given together with a {@code preferredVariants} override).
 */
public record ResolvedLanguage(Language used, Language detected) {
}
