package com.example.backend.integration.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.selfservice.announcement.domain.AnnouncementDraft;
import com.example.backend.selfservice.announcement.domain.AnnouncementMailed;
import com.example.backend.selfservice.announcement.domain.Tone;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class AnnouncementNoticesTest {

    private static final UserId RECIPIENT = new UserId(UUID.randomUUID());
    private final AnnouncementNotices notices = new AnnouncementNotices(URI.create("https://desk.example.com/"));

    @Test
    void theSubjectNamesTheKindTheServiceAndTheTitle() {
        assertThat(notice(Tone.MAINTENANCE, "", null).subject()).isEqualTo("[メンテナンス] 回線: 切り替え工事");
        assertThat(notice(Tone.INFO, "", null).subject()).isEqualTo("[お知らせ] 回線: 切り替え工事");
        assertThat(notice(Tone.OUTAGE, "", null).subject()).isEqualTo("[障害] 回線: 切り替え工事");
    }

    @Test
    void theBodyShowsThePeriodInTheStandardZoneAndLinksToTheStatusPage() {
        Notice open = notice(Tone.MAINTENANCE, "", null);
        assertThat(open.recipient()).isEqualTo(RECIPIENT);
        assertThat(open.body()).isEqualTo("""
                        回線 についてのお知らせです。

                        切り替え工事
                        期間: 2026/12/01 09:00 〜\s

                        ご利用のサービスの稼働状況は、次のページで確かめられます。
                        https://desk.example.com/status
                        """);
        assertThat(notice(Tone.MAINTENANCE, "数分ずつ切れます。", Instant.parse("2026-12-01T02:30:00Z"))
                        .body())
                .contains("期間: 2026/12/01 09:00 〜 2026/12/01 11:30\n\n数分ずつ切れます。\n\nご利用のサービス");
    }

    private Notice notice(Tone tone, String body, @Nullable Instant endsAt) {
        AnnouncementDraft draft = new AnnouncementDraft(
                new ItServiceKey("NET"),
                List.of(),
                "切り替え工事",
                body,
                tone,
                Instant.parse("2026-12-01T00:00:00Z"),
                endsAt);
        return notices.forMailed(new AnnouncementMailed(draft, "回線", Set.of(RECIPIENT)), RECIPIENT);
    }
}
