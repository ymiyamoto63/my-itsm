package com.example.backend.integration.notification.domain;

import com.example.backend.itsm.majorincident.domain.MajorIncidentDeclared;
import com.example.backend.platform.identity.domain.UserId;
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

                依頼の担当者と、影響するサービスの責任者にお知らせしています。

                %s
                """.formatted(
                                declared.declaredBy(),
                                declared.request().value(),
                                declared.summary(),
                                services,
                                baseUrl.resolve("queue/" + declared.request().value())));
    }
}
