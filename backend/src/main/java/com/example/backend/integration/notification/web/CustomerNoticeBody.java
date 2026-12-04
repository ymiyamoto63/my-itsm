package com.example.backend.integration.notification.web;

import com.example.backend.integration.notification.domain.NoticeTemplate;
import jakarta.validation.constraints.NotNull;

record CustomerNoticeBody(
        @NotNull Boolean enabled,
        @NotNull String subject,
        @NotNull String body) {

    NoticeTemplate toTemplate() {
        return new NoticeTemplate(enabled, subject, body);
    }
}
