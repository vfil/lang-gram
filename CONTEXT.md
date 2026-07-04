# lang-gram

An HTTP service that embeds LanguageTool in-process to check text for grammar, style, and spelling issues in English, German, and French, exposing an API contract cloned from LanguageTool's public `/v2/check` and `/v2/languages` endpoints.

## Language

**Check**:
A single request to analyze a piece of text and return the issues found in it. Corresponds to the `/v2/check` operation.
_Avoid_: Analyze, lint, validate

**Match**:
One issue found in text during a Check — a span of text, the Rule that flagged it, and suggested Replacements.
_Avoid_: Error, issue, finding

**Replacement**:
A single suggested correction for a Match.

**Rule**:
The specific grammar/style/spelling check that produced a Match (e.g. subject-verb agreement). Belongs to exactly one Category.
_Avoid_: Check (see Check above, which means something different — a request, not a rule)

**Category**:
A grouping of related Rules (e.g. "Grammar", "Typography").

**Language code**:
An identifier for a language or language variant accepted by Check, e.g. `en`, `en-US`, `de-DE`, `fr`. Restricted in this service to the en/de/fr family.
_Avoid_: Locale

**Auto-detected language**:
The Language code inferred from the text itself when a Check request specifies `language=auto`, chosen only among the en/de/fr family this service supports.
