package com.example.backend.integration.assistant.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class PauseTest {

    @Test
    void waitsAtLeastTheDuration() {
        long started = System.nanoTime();

        new Pause().pause(Duration.ofMillis(50));

        assertThat(Duration.ofNanos(System.nanoTime() - started)).isGreaterThanOrEqualTo(Duration.ofMillis(50));
    }

    @Test
    void stopsWhenTheThreadIsInterrupted() {
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> new Pause().pause(Duration.ofSeconds(10)))
                    .hasMessage("the request to Snowflake was interrupted");
        } finally {
            assertThat(Thread.interrupted()).isTrue();
        }
    }
}
