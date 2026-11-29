package com.example.backend.notification.web;

import com.example.backend.notification.domain.NoticeTemplate;
import jakarta.validation.constraints.NotNull;

record CustomerNoticeBody(
        @NotNull Boolean enabled,
        @NotNull String subject,
        @NotNull String body) {

    NoticeTemplate toTemplate() {
        return new NoticeTemplate(enabled, subject, body);
    }
}
