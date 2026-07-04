# lang-gram

A Spring Boot HTTP service that embeds [LanguageTool](https://dev.languagetool.org/http-server) in-process to check text for grammar, style, and spelling issues in **English, German, and French**. The API contract is inspired by LanguageTool's public `/v2/check` and `/v2/languages` endpoints (JSON in, LanguageTool-shaped JSON out — see [ADR 0002](docs/adr/0002-json-request-languagetool-shaped-response.md)).

For the full design and rationale, see:

- [product/ai-specs/embed-language-tool.md](product/ai-specs/embed-language-tool.md) — the implementation plan
- [CONTEXT.md](CONTEXT.md) — domain vocabulary (Check, Match, Rule, Category, Language code)
- [docs/adr/](docs/adr/) — architectural decisions (in-process embedding, request/response contract, custom language auto-detection)

## Prerequisites

- **Java 25** (the build pins the Gradle toolchain to 25; install e.g. via [SDKMAN](https://sdkman.io): `sdk install java 25-tem`)
- No local Gradle install needed — use the wrapper (`./gradlew`)
- **Docker** (optional, only needed to build/run the container image)

## Running locally

```bash
./gradlew bootRun
```

The first request per language triggers no extra delay — all three languages (en/de/fr) are eagerly warmed up at startup (loading dictionaries/rules), which takes a few seconds and is logged:

```
Language warm-up complete for [en, de, fr] in 5644 ms
```

The app listens on `http://localhost:8080`. Useful endpoints once it's up:

| Endpoint | Purpose |
|---|---|
| `POST /api/v1/check` | Check text for issues |
| `GET /api/v1/languages` | List supported languages (en/de/fr family only) |
| `GET /swagger-ui.html` | Interactive API docs |
| `GET /v3/api-docs` | Raw OpenAPI spec |
| `GET /actuator/health` | Overall health |
| `GET /actuator/health/readiness` | Readiness (gated on language warm-up completing) |
| `GET /actuator/health/liveness` | Liveness |

To run with a specific profile (see [Configuration](#configuration) below):

```bash
./gradlew bootRun --args='--spring.profiles.active=dev'
```

### Example requests

Check English text:

```bash
curl -s -X POST http://localhost:8080/api/v1/check \
  -H "Content-Type: application/json" \
  -d '{"text": "This is a sentance with an eror.", "language": "en-US"}' | python3 -m json.tool
```

Check German text:

```bash
curl -s -X POST http://localhost:8080/api/v1/check \
  -H "Content-Type: application/json" \
  -d '{"text": "Das ist ein Fehler wegen dem Genitiv.", "language": "de-DE"}'
```

Check French text:

```bash
curl -s -X POST http://localhost:8080/api/v1/check \
  -H "Content-Type: application/json" \
  -d "{\"text\": \"Il a mangé la pomme et il a bu de l'eau tout les jours.\", \"language\": \"fr\"}"
```

Auto-detect the language among en/de/fr:

```bash
curl -s -X POST http://localhost:8080/api/v1/check \
  -H "Content-Type: application/json" \
  -d '{"text": "Das ist wunderbar und wir freuen uns sehr auf das Wochenende.", "language": "auto"}'
```

List supported languages:

```bash
curl -s http://localhost:8080/api/v1/languages | python3 -m json.tool
```

See [product/ai-specs/embed-language-tool.md](product/ai-specs/embed-language-tool.md#post-apiv1check) for the full request/response schema, including the optional `motherTongue`, `preferredVariants`, `enabledRules`/`disabledRules`, `enabledCategories`/`disabledCategories`, `enabledOnly`, and `level` fields.

## Running tests

```bash
./gradlew test
```

Tests are integration-only and black-box: each one starts the full Spring context on a random port and sends real HTTP requests to it (no mocking of LanguageTool — see [ADR 0001](docs/adr/0001-embed-languagetool-in-process.md)). Coverage includes:

- `CheckIntegrationTest` — real grammar/spelling matches for English, German, and French; a clean-text case with no matches; `language=auto` detection; and error paths (blank text, oversized text, unsupported language, malformed JSON, undetectable auto-language)
- `LanguageIntegrationTest` — `/api/v1/languages` returns only the en/de/fr family
- `LangGramApplicationTests` — the application context starts and all three languages finish warming up (readiness reports `UP`)

Run a single test class:

```bash
./gradlew test --tests "com.langgram.check.CheckIntegrationTest"
```

Test reports: `build/reports/tests/test/index.html` after running.

## Building

```bash
./gradlew build
```

Produces an executable jar at `build/libs/lang-gram-0.0.1-SNAPSHOT.jar`, runnable directly with `java -jar`.

## Docker

Build and run the container:

```bash
docker build -t lang-gram .
docker run --rm -p 8080:8080 --memory=3g lang-gram
```

LanguageTool with all three languages loaded typically needs a few GB of resident heap. The image defaults to `-Xmx2g` as a starting point (see `JAVA_OPTS` in the [Dockerfile](Dockerfile)) — treat this as a floor to load-test and tune, not a final number, and give the container a memory limit comfortably above `-Xmx` (e.g. `--memory=3g`) to leave headroom for off-heap/native data structures. Override at runtime if needed:

```bash
docker run --rm -p 8080:8080 --memory=4g -e JAVA_OPTS="-Xms1g -Xmx3g" lang-gram
```

The image has a built-in `HEALTHCHECK` against `/actuator/health/readiness`.

## Configuration

Profile-based configuration lives in `src/main/resources/`:

- `application.yml` — defaults (port 8080, Actuator/springdoc wiring, readiness group including language warm-up)
- `application-dev.yml` — verbose logging, full health details
- `application-prod.yml` — structured (ECS-format) JSON console logging, hidden health details

Activate a profile with `SPRING_PROFILES_ACTIVE=prod` (env var) or `--spring.profiles.active=prod` (arg).

## Project structure

```
src/main/java/com/langgram/
├── LangGramApplication.java
├── check/       # POST /api/v1/check: DTOs, controller, TextCheckService
├── language/    # GET /api/v1/languages, language resolution + auto-detect, startup warm-up
├── config/      # springdoc OpenAPI config
└── error/       # RFC 7807 ProblemDetail exception handling
```
