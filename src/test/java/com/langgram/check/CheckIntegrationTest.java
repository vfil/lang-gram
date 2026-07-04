package com.langgram.check;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Black-box tests against the real HTTP API (no mocking LanguageTool, per ADR 0001):
 * every test sends an actual HTTP request to a running instance and checks the response.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CheckIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void findsSpellingMistakeInEnglishText() {
        ResponseEntity<CheckResponse> response = check(minimalRequest("This is a sentance with an eror.", "en-US"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        CheckResponse body = response.getBody();
        assertThat(body.language().code()).isEqualTo("en-US");
        assertThat(body.matches()).isNotEmpty();
        assertThat(body.matches()).anyMatch(m -> "MORFOLOGIK_RULE_EN_US".equals(m.rule().id()));
    }

    @Test
    void findsGrammarErrorInGermanText() {
        ResponseEntity<CheckResponse> response = check(minimalRequest("Das ist ein Fehler wegen dem Genitiv.", "de-DE"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        CheckResponse body = response.getBody();
        assertThat(body.language().code()).isEqualTo("de-DE");
        assertThat(body.matches()).isNotEmpty();
    }

    @Test
    void findsAgreementErrorInFrenchText() {
        ResponseEntity<CheckResponse> response = check(
                minimalRequest("Il a mangé la pomme et il a bu de l'eau tout les jours.", "fr"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        CheckResponse body = response.getBody();
        assertThat(body.language().code()).isEqualTo("fr");
        assertThat(body.matches()).isNotEmpty();
    }

    @Test
    void cleanTextProducesNoMatches() {
        ResponseEntity<CheckResponse> response = check(minimalRequest("This is a perfectly correct sentence.", "en-US"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().matches()).isEmpty();
    }

    @Test
    void autoDetectsGermanText() {
        ResponseEntity<CheckResponse> response = check(minimalRequest(
                "Das ist wunderbar und wir freuen uns sehr auf das Wochenende in Berlin.", "auto"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().language().detectedLanguage().code()).isEqualTo("de");
    }

    @Test
    void blankTextIsRejectedWithProblemDetail() {
        ResponseEntity<String> response = post("{\"text\":\"\",\"language\":\"en-US\"}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response.getBody()).contains("\"status\":400");
    }

    @Test
    void unsupportedLanguageIsRejectedWithProblemDetail() {
        ResponseEntity<String> response = post("{\"text\":\"Hola amigo\",\"language\":\"es\"}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("Unsupported language");
    }

    @Test
    void oversizedTextIsRejectedWithProblemDetail() {
        String tooLong = "a".repeat(20_001);
        ResponseEntity<String> response = post("{\"text\":\"" + tooLong + "\",\"language\":\"en-US\"}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("20000 characters");
    }

    @Test
    void malformedJsonIsRejectedWithProblemDetail() {
        ResponseEntity<String> response = post("{not valid json");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("Malformed request body");
    }

    @Test
    void undetectableAutoLanguageIsRejectedWithProblemDetail() {
        ResponseEntity<String> response = post("{\"text\":\"1234 !@#$ 5678\",\"language\":\"auto\"}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("Could not auto-detect");
    }

    private static CheckRequest minimalRequest(String text, String language) {
        return new CheckRequest(text, language, null, null, null, null, null, null, null, null);
    }

    private ResponseEntity<CheckResponse> check(CheckRequest request) {
        return restTemplate.postForEntity(url(), request, CheckResponse.class);
    }

    private ResponseEntity<String> post(String rawJson) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.postForEntity(url(), new HttpEntity<>(rawJson, headers), String.class);
    }

    private String url() {
        return "http://localhost:" + port + "/api/v1/check";
    }
}
