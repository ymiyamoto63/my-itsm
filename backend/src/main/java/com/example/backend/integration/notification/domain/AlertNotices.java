package com.example.backend.integration.notification.domain;

import com.example.backend.alerting.alert.domain.Alert;
import com.example.backend.alerting.alert.domain.EscalationStep;
import com.example.backend.platform.identity.domain.UserId;
import java.net.URI;

public record AlertNotices(URI baseUrl) {

    public Notice forEscalated(Alert alert, EscalationStep step, UserId recipient) {
        return new Notice(
                recipient, "[" + alert.supportDesk().value() + "] 確認されていないアラート: " + alert.message(), """
                アラート「%s」が届いてから %d 分たっても、まだ確認されていません。
                エスカレーションの手順で、あなたにお知らせしています。確認してください。

                %s
                """.formatted(
                                alert.message(), step.afterMinutes(), link(alert)));
    }

    public Notice forRaised(Alert alert, UserId recipient) {
        String reason =
                recipient.equals(alert.responder()) ? "いまの当番はあなたです。確認してください。" : "当番が決まっていないため、管理者のみなさんにお知らせしています。";
        String details = alert.description().isEmpty() ? "" : alert.description() + "\n\n";
        return new Notice(
                recipient,
                "[" + alert.supportDesk().value() + "] アラート (優先度 "
                        + alert.priority().label() + "): " + alert.message(),
                """
                アラート「%s」が届きました。
                %s

                %s%s
                """.formatted(alert.message(), reason, details, link(alert)));
    }

    private String link(Alert alert) {
        return baseUrl.resolve("alerts/" + alert.id().value()).toString();
    }
}
