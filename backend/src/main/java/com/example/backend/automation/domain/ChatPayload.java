package com.example.backend.automation.domain;

import com.example.backend.request.domain.Priority;
import java.util.List;
import java.util.Map;

public final class ChatPayload {

    private ChatPayload() {}

    public static Map<String, Object> of(ChatService service, String message, WebhookEvent event) {
        return switch (service) {
            case SLACK -> slack(message, event);
            case TEAMS -> teams(message, event);
        };
    }

    static String priorityLabel(Priority priority) {
        return switch (priority) {
            case HIGHEST -> "最高";
            case HIGH -> "高";
            case MEDIUM -> "中";
            case LOW -> "低";
            case LOWEST -> "最低";
        };
    }

    private static String title(WebhookEvent event) {
        return event.request() + " " + event.summary();
    }

    private static String details(WebhookEvent event) {
        return "ステータス: " + event.status() + " · 優先度: " + priorityLabel(event.priority());
    }

    private static Map<String, Object> slack(String message, WebhookEvent event) {
        return Map.of(
                "text",
                message + " " + title(event),
                "blocks",
                List.of(
                        Map.of(
                                "type",
                                "section",
                                "text",
                                Map.of(
                                        "type",
                                        "mrkdwn",
                                        "text",
                                        slackEscaped(message) + "\n*<" + event.link() + "|" + slackEscaped(title(event))
                                                + ">*")),
                        Map.of(
                                "type",
                                "context",
                                "elements",
                                List.of(Map.of("type", "mrkdwn", "text", slackEscaped(details(event)))))));
    }

    private static String slackEscaped(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static Map<String, Object> teams(String message, WebhookEvent event) {
        Map<String, Object> card = Map.of(
                "$schema",
                "http://adaptivecards.io/schemas/adaptive-card.json",
                "type",
                "AdaptiveCard",
                "version",
                "1.4",
                "body",
                List.of(
                        Map.of("type", "TextBlock", "text", message, "wrap", true),
                        Map.of("type", "TextBlock", "text", title(event), "weight", "Bolder", "wrap", true),
                        Map.of(
                                "type",
                                "FactSet",
                                "facts",
                                List.of(
                                        Map.of("title", "ステータス", "value", event.status()),
                                        Map.of("title", "優先度", "value", priorityLabel(event.priority()))))),
                "actions",
                List.of(Map.of(
                        "type",
                        "Action.OpenUrl",
                        "title",
                        "依頼を開く",
                        "url",
                        event.link().toString())));
        return Map.of(
                "type",
                "message",
                "attachments",
                List.of(Map.of("contentType", "application/vnd.microsoft.card.adaptive", "content", card)));
    }
}
