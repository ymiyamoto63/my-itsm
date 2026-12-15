package com.example.backend.integration.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class AssistantQuestionTest {

    @Test
    @Requirement(id = "R69-0-227")
    void sendsTheLatestTurnsAndThenTheQuestionWithTheScreen() {
        List<ConversationTurn> history = IntStream.range(0, AssistantQuestion.HISTORY_LIMIT + 2)
                .mapToObj(index -> new ConversationTurn(ConversationTurn.Speaker.USER, "問 " + index))
                .toList();

        List<ConversationTurn> prompt = new AssistantQuestion(history, "要約して", null).prompt("依頼 NET-1: 遅い");

        assertThat(prompt).hasSize(AssistantQuestion.HISTORY_LIMIT + 1);
        assertThat(prompt.getFirst().text()).isEqualTo("問 2");
        assertThat(prompt.getLast().speaker()).isEqualTo(ConversationTurn.Speaker.USER);
        assertThat(prompt.getLast().text())
                .contains("<画面>\n依頼 NET-1: 遅い\n</画面>")
                .endsWith("質問: 要約して");
        assertThat(new AssistantQuestion(List.of(), "VPN", null).prompt(null))
                .containsExactly(new ConversationTurn(ConversationTurn.Speaker.USER, "VPN"));
    }

    @Test
    @Requirement(id = "R69-0-227", value = "AI アシスタントへの質問は空にできず 2,000 文字までで、会話の履歴は直近の 10 件だけを送る")
    void refusesAnEmptyOrTooLongQuestionAndShortensLongTurns() {
        assertThatThrownBy(() -> new AssistantQuestion(List.of(), " ", null)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new AssistantQuestion(List.of(), "あ".repeat(AssistantQuestion.TEXT_LIMIT + 1), null))
                .isInstanceOf(InvalidInputException.class);
        assertThat(new ConversationTurn(ConversationTurn.Speaker.ASSISTANT, "い".repeat(ConversationTurn.TEXT_LIMIT + 5))
                        .text())
                .hasSize(ConversationTurn.TEXT_LIMIT);
    }
}
