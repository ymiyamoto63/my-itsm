package com.example.backend.integration.assistant.infrastructure;

final class SnowflakeFailedException extends RuntimeException {

    SnowflakeFailedException(String message) {
        super(message);
    }
}
