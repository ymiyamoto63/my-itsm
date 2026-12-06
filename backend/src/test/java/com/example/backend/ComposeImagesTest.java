package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ComposeImagesTest {

    private static final String COMPOSE = """
            services:
              db:
                image: postgres:18.7-alpine
              mailpit:
                image: axllent/mailpit:v1.34.1
              backend:
                build: ./backend
            """;

    @Test
    void testsRunTheImagesThatComposeRuns() {
        assertThat(ComposeImages.imageOf(COMPOSE, "postgres")).isEqualTo("postgres:18.7-alpine");
        assertThat(ComposeImages.imageOf(COMPOSE, "axllent/mailpit")).isEqualTo("axllent/mailpit:v1.34.1");
    }

    @Test
    void readsTheRepositoryComposeFile() {
        assertThat(ComposeImages.of("postgres").getRepository()).isEqualTo("postgres");
    }

    @Test
    void anImageThatComposeDoesNotRunIsAnError() {
        assertThatThrownBy(() -> ComposeImages.imageOf(COMPOSE, "redis"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("compose.yaml has no redis image");
    }
}
