package com.example.backend.automation.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.StatusCategory;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ChatPayloadTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static WebhookEvent event(String summary, Priority priority) {
        return new WebhookEvent(
                "知らせる",
                Trigger.REQUEST_CREATED,
                "IT-7",
                summary,
                "対応中",
                StatusCategory.IN_PROGRESS,
                priority,
                "アリス",
                null,
                URI.create("https://desk.example.com/queue/IT-7"),
                Instant.EPOCH);
    }

    @Test
    void slackGetsALinkedTitleAndEscapedText() {
        String body = JSON.writeValueAsString(
                ChatPayload.of(ChatService.SLACK, "見て <すぐ> & 対応", event("A<B>&C", Priority.HIGH)));

        assertThat(JsonPath.<String>read(body, "$.text")).isEqualTo("見て <すぐ> & 対応 IT-7 A<B>&C");
        assertThat(JsonPath.<String>read(body, "$.blocks[0].type")).isEqualTo("section");
        assertThat(JsonPath.<String>read(body, "$.blocks[0].text.type")).isEqualTo("mrkdwn");
        assertThat(JsonPath.<String>read(body, "$.blocks[0].text.text"))
                .isEqualTo("見て &lt;すぐ&gt; &amp; 対応\n*<https://desk.example.com/queue/IT-7|IT-7 A&lt;B&gt;&amp;C>*");
        assertThat(JsonPath.<String>read(body, "$.blocks[1].type")).isEqualTo("context");
        assertThat(JsonPath.<String>read(body, "$.blocks[1].elements[0].type")).isEqualTo("mrkdwn");
        assertThat(JsonPath.<String>read(body, "$.blocks[1].elements[0].text")).isEqualTo("ステータス: 対応中 · 優先度: 高");
    }

    @Test
    void teamsGetsAnAdaptiveCardWithALink() {
        String body =
                JSON.writeValueAsString(ChatPayload.of(ChatService.TEAMS, "新しい依頼", event("PC が動かない", Priority.LOW)));

        assertThat(JsonPath.<String>read(body, "$.type")).isEqualTo("message");
        assertThat(JsonPath.<String>read(body, "$.attachments[0].contentType"))
                .isEqualTo("application/vnd.microsoft.card.adaptive");
        String card = "$.attachments[0].content";
        assertThat(JsonPath.<String>read(body, card + ".$schema"))
                .isEqualTo("http://adaptivecards.io/schemas/adaptive-card.json");
        assertThat(JsonPath.<String>read(body, card + ".type")).isEqualTo("AdaptiveCard");
        assertThat(JsonPath.<String>read(body, card + ".version")).isEqualTo("1.4");
        assertThat(JsonPath.<List<String>>read(body, card + ".body[*].type"))
                .containsExactly("TextBlock", "TextBlock", "FactSet");
        assertThat(JsonPath.<String>read(body, card + ".body[0].text")).isEqualTo("新しい依頼");
        assertThat(JsonPath.<Boolean>read(body, card + ".body[0].wrap")).isTrue();
        assertThat(JsonPath.<String>read(body, card + ".body[1].text")).isEqualTo("IT-7 PC が動かない");
        assertThat(JsonPath.<String>read(body, card + ".body[1].weight")).isEqualTo("Bolder");
        assertThat(JsonPath.<Boolean>read(body, card + ".body[1].wrap")).isTrue();
        assertThat(JsonPath.<List<String>>read(body, card + ".body[2].facts[*].title"))
                .containsExactly("ステータス", "優先度");
        assertThat(JsonPath.<List<String>>read(body, card + ".body[2].facts[*].value"))
                .containsExactly("対応中", "低");
        assertThat(JsonPath.<String>read(body, card + ".actions[0].type")).isEqualTo("Action.OpenUrl");
        assertThat(JsonPath.<String>read(body, card + ".actions[0].title")).isEqualTo("依頼を開く");
        assertThat(JsonPath.<String>read(body, card + ".actions[0].url"))
                .isEqualTo("https://desk.example.com/queue/IT-7");
    }

    @Test
    void everyPriorityHasItsOwnLabel() {
        List<String> labels =
                Arrays.stream(Priority.values()).map(ChatPayload::priorityLabel).toList();

        assertThat(labels).containsExactly("最高", "高", "中", "低", "最低");
    }
}
