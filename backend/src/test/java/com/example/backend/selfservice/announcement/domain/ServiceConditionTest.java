package com.example.backend.selfservice.announcement.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ServiceConditionTest {

    private static final Instant NOW = Instant.parse("2026-12-06T00:00:00Z");

    @Test
    @Requirement(id = "R69-0-355")
    void anOutageOutranksMaintenanceAndInformationDoesNotChangeTheCondition() {
        assertThat(ServiceCondition.of(List.of())).isEqualTo(ServiceCondition.OPERATIONAL);
        assertThat(ServiceCondition.of(List.of(announcement(Tone.INFO, NOW)))).isEqualTo(ServiceCondition.OPERATIONAL);
        assertThat(ServiceCondition.of(List.of(announcement(Tone.INFO, NOW), announcement(Tone.MAINTENANCE, NOW))))
                .isEqualTo(ServiceCondition.MAINTENANCE);
        assertThat(ServiceCondition.of(List.of(announcement(Tone.MAINTENANCE, NOW), announcement(Tone.OUTAGE, NOW))))
                .isEqualTo(ServiceCondition.OUTAGE);
    }

    @Test
    @Requirement(id = "R69-0-355")
    void workIsUpcomingFromJustAfterNowUntilTheEndOfTheWindow() {
        assertThat(announcement(Tone.MAINTENANCE, NOW).isUpcomingAt(NOW)).isFalse();
        assertThat(announcement(Tone.MAINTENANCE, NOW.plusSeconds(1)).isUpcomingAt(NOW))
                .isTrue();
        assertThat(announcement(Tone.OUTAGE, NOW.plus(Announcement.UPCOMING)).isUpcomingAt(NOW))
                .isTrue();
        assertThat(announcement(Tone.OUTAGE, NOW.plus(Announcement.UPCOMING).plusSeconds(1))
                        .isUpcomingAt(NOW))
                .isFalse();
        assertThat(announcement(Tone.INFO, NOW.plusSeconds(1)).isUpcomingAt(NOW))
                .isFalse();
    }

    @Test
    @Requirement(id = "R69-0-355")
    void theStatusTakesItsConditionFromTheAnnouncementsShownNow() {
        ServiceStatus status = new ServiceStatus(
                new ItServiceKey("ST"),
                "サービス",
                List.of(announcement(Tone.OUTAGE, NOW)),
                List.of(announcement(Tone.MAINTENANCE, NOW.plusSeconds(60))));

        assertThat(status.condition()).isEqualTo(ServiceCondition.OUTAGE);
    }

    private static Announcement announcement(Tone tone, Instant startsAt) {
        return new Announcement(
                new AnnouncementId(UUID.randomUUID()),
                new AnnouncementDraft(null, List.of(), "件名", "", tone, startsAt, null),
                null);
    }
}
