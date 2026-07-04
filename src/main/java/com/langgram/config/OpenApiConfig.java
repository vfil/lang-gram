package com.langgram.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI langGramOpenApi() {
        return new OpenAPI().info(new Info()
                .title("lang-gram")
                .description("Embeds LanguageTool to check English, German, and French text for grammar, "
                        + "style, and spelling issues. Contract inspired by LanguageTool's public /v2/check "
                        + "and /v2/languages endpoints (see docs/adr/0002).")
                .version("v1"));
    }
}
