package com.example.backend.integration.notification.domain;

import java.util.List;

public enum CustomerEvent {
    SUBMITTED,
    REPLIED,
    STATUS_CHANGED;

    public List<String> placeholders() {
        return switch (this) {
            case SUBMITTED -> List.of("name", "key", "summary", "link");
            case REPLIED -> List.of("name", "key", "summary", "link", "sender", "comment");
            case STATUS_CHANGED -> List.of("name", "key", "summary", "link", "status", "rating");
        };
    }

    public NoticeTemplate standard() {
        return switch (this) {
            case SUBMITTED -> new NoticeTemplate(true, "依頼を受け付けました: {{summary}}", """
                    {{name}} さん

                    依頼を受け付けました。担当者から連絡しますので、しばらくお待ちください。

                    {{key}} {{summary}}
                    {{link}}
                    """);
            case REPLIED -> new NoticeTemplate(true, "{{sender}}から返信がありました", """
                    {{name}} さん

                    {{sender}}から返信がありました。

                    {{comment}}

                    依頼のページから返信できます。
                    {{link}}
                    """);
            case STATUS_CHANGED -> new NoticeTemplate(true, "ステータスが「{{status}}」になりました", """
                    {{name}} さん

                    依頼「{{summary}}」のステータスが「{{status}}」になりました。
                    {{rating}}
                    {{link}}
                    """);
        };
    }
}
