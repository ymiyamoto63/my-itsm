package com.example.backend.notification.domain;

import com.example.backend.identity.domain.UserId;
import com.example.backend.majorincident.domain.MajorIncidentDeclared;
import java.net.URI;

public record MajorIncidentNotices(URI baseUrl) {

    public Notice forDeclared(MajorIncidentDeclared declared, UserId recipient) {
        String services = declared.services().isEmpty()
                ? "影響するサービスはまだ結び付けられていません。"
                : "影響するサービス: " + String.join("、", declared.services());
        return new Notice(
                recipient, "[重大インシデント] " + declared.request().value() + " " + declared.summary(), """
                %sさんが %s「%s」を重大インシデントと宣言しました。
                %s

                管理者、依頼の担当者、影響するサービスの責任者にお知らせしています。

                %s
                """.formatted(
                                declared.declaredBy(),
                                declared.request().value(),
                                declared.summary(),
                                services,
                                baseUrl.resolve("queue/" + declared.request().value())));
    }
}
