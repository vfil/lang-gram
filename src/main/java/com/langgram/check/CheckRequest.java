package com.langgram.check;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CheckRequest(
        @NotBlank @Size(max = 20_000, message = "text must be at most 20000 characters") String text,
        @NotBlank String language,
        String motherTongue,
        List<String> preferredVariants,
        List<String> enabledRules,
        List<String> disabledRules,
        List<String> enabledCategories,
        List<String> disabledCategories,
        Boolean enabledOnly,
        CheckLevel level) {
}
