package com.langgram.language;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class LanguageIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void listsOnlyEnglishGermanAndFrench() {
        ResponseEntity<LanguageSummary[]> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/api/v1/languages", LanguageSummary[].class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<LanguageSummary> languages = List.of(response.getBody());

        assertThat(languages).isNotEmpty();
        Set<String> shortCodes = languages.stream().map(LanguageSummary::code).collect(java.util.stream.Collectors.toSet());
        assertThat(shortCodes).isEqualTo(SupportedLanguages.SHORT_CODES);

        assertThat(languages).anyMatch(l -> "en-US".equals(l.longCode()));
        assertThat(languages).anyMatch(l -> "de-DE".equals(l.longCode()));
        assertThat(languages).anyMatch(l -> "fr".equals(l.longCode()));
    }
}
