package com.example.backend.integration.notification.domain;

import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.selfservice.announcement.domain.AnnouncementDraft;
import com.example.backend.selfservice.announcement.domain.AnnouncementMailed;
import com.example.backend.selfservice.announcement.domain.Tone;
import java.net.URI;
import java.time.Instant;
import java.time.format.DateTimeFormatter;

public record AnnouncementNotices(URI baseUrl) {

    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")
            .withZone(BusinessCalendar.standard().zone());

    public Notice forMailed(AnnouncementMailed mailed, UserId recipient) {
        AnnouncementDraft announcement = mailed.announcement();
        Instant endsAt = announcement.endsAt();
        String period = SHOWN.format(announcement.startsAt()) + " 〜 " + (endsAt == null ? "" : SHOWN.format(endsAt));
        String body = announcement.body().isEmpty() ? "" : announcement.body() + "\n\n";
        return new Notice(
                recipient,
                "[" + label(announcement.tone()) + "] " + mailed.itServiceName() + ": " + announcement.title(),
                """
                %s についてのお知らせです。

                %s
                期間: %s

                %sご利用のサービスの稼働状況は、次のページで確かめられます。
                %s
                """.formatted(mailed.itServiceName(), announcement.title(), period, body, baseUrl.resolve("status")));
    }

    private static String label(Tone tone) {
        return switch (tone) {
            case INFO -> "お知らせ";
            case MAINTENANCE -> "メンテナンス";
            case OUTAGE -> "障害";
        };
    }
}
