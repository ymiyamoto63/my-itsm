package com.example.backend.integration.assistant.domain;

import com.example.backend.shared.domain.Text;
import java.util.List;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

public record AssistantQuestion(
        List<ConversationTurn> history,
        String text,
        @Nullable ScreenContext context) {

    public static final int HISTORY_LIMIT = 10;
    public static final int TEXT_LIMIT = 2_000;

    public AssistantQuestion {
        history = List.copyOf(history.subList(Math.max(0, history.size() - HISTORY_LIMIT), history.size()));
        text = Text.required(text, "question", TEXT_LIMIT);
    }

    public List<ConversationTurn> prompt(@Nullable String screen) {
        String asked = screen == null ? text : "次の画面を見ながら質問しています。\n<画面>\n" + screen + "\n</画面>\n\n質問: " + text;
        return Stream.concat(history.stream(), Stream.of(new ConversationTurn(ConversationTurn.Speaker.USER, asked)))
                .toList();
    }
}
