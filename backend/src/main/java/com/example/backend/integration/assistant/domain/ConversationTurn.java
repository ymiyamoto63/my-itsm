package com.example.backend.integration.assistant.domain;

public record ConversationTurn(Speaker speaker, String text) {

    public static final int TEXT_LIMIT = 4_000;

    public enum Speaker {
        USER,
        ASSISTANT
    }

    public ConversationTurn {
        text = text.substring(0, Math.min(text.length(), TEXT_LIMIT));
    }
}
