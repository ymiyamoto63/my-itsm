package com.example.backend.notification.domain;

import com.example.backend.alert.domain.Alert;
import com.example.backend.identity.domain.UserId;
import java.net.URI;

public record AlertNotices(URI baseUrl) {

    public Notice forRaised(Alert alert, UserId recipient) {
        String reason =
                recipient.equals(alert.responder()) ? "いまの当番はあなたです。確認してください。" : "当番が決まっていないため、管理者のみなさんにお知らせしています。";
        String details = alert.description().isEmpty() ? "" : alert.description() + "\n\n";
        return new Notice(
                recipient,
                "[" + alert.project().value() + "] アラート (優先度 "
                        + alert.priority().label() + "): " + alert.message(),
                """
                アラート「%s」が届きました。
                %s

                %s%s
                """.formatted(
                                alert.message(),
                                reason,
                                details,
                                baseUrl.resolve("/alerts/" + alert.id().value())));
    }
}
