package com.example.backend.integration.assistant.infrastructure;

import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
class Pause {

    void pause(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new SnowflakeFailedException("the request to Snowflake was interrupted");
        }
    }
}
