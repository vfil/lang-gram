# Embed LanguageTool — Spring Boot HTTP Service

**Status: implemented.** All 10 steps below are built, tested (`./gradlew test`, 12 passing tests), and manually verified end-to-end including a real `docker build`/`docker run`. See [README.md](../../README.md) for how to run it. Two details below were adjusted from the original plan after hitting real constraints while implementing — see the "Implementation notes" section at the end.

## Goal

An HTTP service that embeds [LanguageTool](https://dev.languagetool.org/http-server) in-process to check text for grammar, style, and spelling issues in **English, German, and French**. v1 clones the contract of LanguageTool's public `/v2/check` and `/v2/languages` endpoints (see [swagger spec](https://languagetool.org/http-api/languagetool-swagger.json)), adapted to a JSON-first, idiomatic Spring Boot API. Future iterations will customize checking behavior (custom rules, filtering, etc.) — this plan only covers the cloned baseline.

See [`CONTEXT.md`](../../CONTEXT.md) for domain vocabulary (Check, Match, Rule, Category, Language code) and [`docs/adr/`](../../docs/adr/) for the two architectural decisions made while scoping this (in-process embedding; JSON request / LanguageTool-shaped response).

## Non-goals for v1

- The `/words`, `/words/add`, `/words/delete` personal-dictionary endpoints — these require a premium `username`/`apiKey` account system we don't have.
- The `data` (annotated/markup text) request parameter — plain `text` only.
- Authentication/authorization — open for v1, but the web layer should leave a seam for adding it later.
- Languages beyond English, German, French.
- Instance pooling/pipeline reuse for LanguageTool — start with a new `JLanguageTool` per request; revisit only if profiling shows it's a bottleneck.

## Stack

- **Java 25** (current LTS as of 2026).
- **Spring Boot 4.1.0** (current stable as of 2026-06).
- **Gradle** build.
- Base package: `com.langgram`.

Dependencies: `spring-boot-starter-web`, `spring-boot-starter-validation`, `spring-boot-starter-actuator`, `springdoc-openapi-starter-webmvc-ui`, `org.languagetool:languagetool-core`, `org.languagetool:language-en`, `org.languagetool:language-de`, `org.languagetool:language-fr` (pulls in the n-gram-based language detector used for auto-detection).

## API contract

Base path: **`/api/v1`** — deliberately not `/v2` (LanguageTool's own prefix), since the request wire format already diverges from the real API and reusing `/v2` would imply false byte-compatibility (see [ADR 0002](../../docs/adr/0002-json-request-languagetool-shaped-response.md)).

### `POST /api/v1/check`

Request body (JSON):

```json
{
  "text": "string, required, max 20000 chars",
  "language": "string, required — e.g. en, en-US, de-DE, fr, or 'auto'",
  "motherTongue": "string, optional",
  "preferredVariants": ["string, ..."],
  "enabledRules": ["string, ..."],
  "disabledRules": ["string, ..."],
  "enabledCategories": ["string, ..."],
  "disabledCategories": ["string, ..."],
  "enabledOnly": false,
  "level": "DEFAULT | PICKY"
}
```

List-valued parameters are JSON arrays rather than LanguageTool's comma-separated strings, matching the "idiomatic JSON" decision. `language` accepts any code LanguageTool itself resolves within the en/de/fr family (`en`, `en-US`, `en-GB`, `de`, `de-DE`, `de-AT`, `de-CH`, `fr`, ...) or `auto`; anything outside that family is rejected with 400.

Response body (JSON) — mirrors LanguageTool's real response shape verbatim:

```json
{
  "software": { "name": "...", "version": "...", "buildDate": "...", "apiVersion": 1, "premium": false },
  "language": {
    "name": "...", "code": "...",
    "detectedLanguage": { "name": "...", "code": "..." }
  },
  "matches": [
    {
      "message": "...",
      "shortMessage": "...",
      "offset": 0,
      "length": 0,
      "replacements": [{ "value": "..." }],
      "context": { "text": "...", "offset": 0, "length": 0 },
      "sentence": "...",
      "rule": {
        "id": "...",
        "subId": "...",
        "description": "...",
        "urls": [{ "value": "..." }],
        "issueType": "...",
        "category": { "id": "...", "name": "..." }
      }
    }
  ]
}
```

### `GET /api/v1/languages`

No parameters. Returns the languages actually available on the classpath (en/de/fr family only), same shape as the real endpoint:

```json
[
  { "name": "English (US)", "code": "en-US", "longCode": "en-US" }
]
```

### Errors

All errors use Spring's built-in **RFC 7807 `ProblemDetail`** (`type`/`title`/`status`/`detail`/`instance`), produced by a `@RestControllerAdvice`. Cases: blank/oversized `text` (400), unsupported/unresolvable `language` (400), malformed JSON (400), unexpected failures (500).

## Implementation steps

1. **Scaffold the project.** Gradle, Java 25, Spring Boot 4.1.0, `com.langgram` base package, the dependencies listed above.
2. **Language resolution & warm-up.**
   - A component that resolves an incoming language code to a LanguageTool `Language`, restricted to the en/de/fr family (reject everything else at resolution time, not by hand-maintaining a code list).
   - An `ApplicationRunner` (or `SmartLifecycle`) that eagerly constructs and discards a `JLanguageTool` per supported language at startup, forcing dictionary/rule/n-gram data to load before the app accepts traffic.
   - A custom `HealthIndicator` (wired into Actuator readiness) that reports `UP` only once warm-up has completed, so orchestrators don't route traffic to an instance still loading dictionaries.
3. **Checking service.** Given a validated request: resolve the `Language` (explicit code, or auto-detect among en/de/fr via a small custom detector when `language=auto` — see [ADR 0003](../../docs/adr/0003-custom-language-auto-detection.md)); construct a new `JLanguageTool` for that language; apply `enabledRules`/`disabledRules`/`enabledCategories`/`disabledCategories`/`enabledOnly`/`level`/`motherTongue` via `JLanguageTool`'s native rule-management methods; run `check()`; map the resulting `RuleMatch` list into the response DTOs above.
4. **Language listing service.** Enumerate LanguageTool's `Languages.get()` results, filtered to the en/de/fr family, into the `/languages` response shape.
5. **Web layer.** `CheckController` (`POST /api/v1/check`) and `LanguageController` (`GET /api/v1/languages`); request DTO as a `record` with Bean Validation (`@NotBlank`, `@Size(max = 20000)` on `text`, `@NotBlank` on `language`); response DTOs as `record`s matching the documented shape exactly.
6. **Error handling.** `@RestControllerAdvice` translating validation failures, unresolvable-language errors, and unexpected exceptions into `ProblemDetail` responses with correct status codes.
7. **API documentation.** Wire `springdoc-openapi`; annotate controllers/DTOs so `/swagger-ui.html` and `/v3/api-docs` accurately reflect the contract above, including error response schemas.
8. **Observability & config.** Actuator (`health`, `info`, `metrics`, readiness gated per step 2); structured (JSON) logging for non-local profiles; `application.yml` split by profile (`default`/`dev`/`prod`) externalizing server port, log level, and the text-length limit.
9. **Containerization.** Multi-stage `Dockerfile` (Gradle build stage → slim JRE 25 runtime stage). Document starting memory guidance: en+de+fr loaded typically needs **at least ~2 GB heap** (`-Xmx2g` as a floor, not a target) with the container memory limit set comfortably above that to leave room for off-heap/native LanguageTool data structures — treat as a starting point to load-test and tune, not a final number.
10. **Tests.** Integration-only, black-box against the real HTTP API (per the "test through the real stack, no mocking LanguageTool" decision): `@SpringBootTest` with a random port, hitting `/api/v1/check` and `/api/v1/languages` for each of en/de/fr with known-bad sentences and asserting expected matches; explicit `language=auto` cases; error-path tests (blank text, oversized text, unsupported language, malformed JSON) asserting `ProblemDetail` shape and status codes; a context-load test confirming startup warm-up succeeds for all three languages.

## Future customization (explicitly out of scope now)

The checking service (step 3) is the seam for future work: adding custom `Rule`s to the `JLanguageTool` instance, filtering/re-ranking `Match`es, or supporting more languages. The web layer (step 5) is the seam for adding auth later without reshaping controllers.

## Implementation notes

Two things surfaced only once the code actually ran, both worth knowing before touching this codebase:

- **Auto-detection isn't LanguageTool's built-in `LanguageIdentifier`.** That class's static initializer hard-requires Spanish/Catalan/Portuguese modules on the classpath even when unused, which conflicts with keeping the footprint to en/de/fr only. See [ADR 0003](../../docs/adr/0003-custom-language-auto-detection.md) for the (small, dictionary-based) replacement.
- **Spring Boot 4.1 restructured several modules** relative to Boot 3: Actuator's health API moved to `org.springframework.boot.health.contributor` (`spring-boot-health`); `TestRestTemplate` moved to `org.springframework.boot.resttestclient` and needs both the `spring-boot-restclient` dependency and `@AutoConfigureTestRestTemplate` to be usable in tests (no longer auto-registered); and the default JSON stack is now **Jackson 3** (`tools.jackson.*`), which rejects a missing JSON field for a primitive record component instead of defaulting it — hence `CheckRequest.enabledOnly` is a boxed `Boolean`, and `build.gradle` passes `-parameters` to `javac` so Jackson can bind JSON fields to record component names at all.
