package com.example.backend.servicedesk.servicefile.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.Audience;
import com.example.backend.platform.itservice.domain.Reader;
import com.example.backend.platform.itservice.domain.Readership;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class ServiceFileTest {

    private static final Instant NOW = Instant.parse("2026-12-10T00:00:00Z");
    private static final UserId UPLOADER = new UserId(UUID.randomUUID());
    private static final Reader STAFF = new Reader(true, true, customer -> false);
    private static final Reader CONTRACTED = new Reader(false, true, customer -> false);
    private static final Reader STRANGER = new Reader(false, false, customer -> false);

    @Test
    @Requirement(id = "R69-0-95")
    void customersSeeOnlyPublishedFilesWithinTheirAudience() {
        assertThat(file(FileState.PUBLISHED, Audience.CONTRACTED, null).isShownTo(CONTRACTED, NOW))
                .isTrue();
        assertThat(file(FileState.PUBLISHED, Audience.CONTRACTED, null).isShownTo(STRANGER, NOW))
                .isFalse();
        assertThat(file(FileState.AWAITING_APPROVAL, Audience.PUBLIC, null).isShownTo(STRANGER, NOW))
                .isFalse();
        assertThat(file(FileState.DECLINED, Audience.PUBLIC, null).isShownTo(STRANGER, NOW))
                .isFalse();
        assertThat(file(FileState.DECLINED, Audience.STAFF, null).isShownTo(STAFF, NOW))
                .isTrue();
    }

    @Test
    @Requirement(id = "R69-0-99")
    void anExpiredFileIsHiddenFromCustomersFromItsExpiry() {
        assertThat(file(FileState.PUBLISHED, Audience.PUBLIC, NOW.plusSeconds(1))
                        .isShownTo(STRANGER, NOW))
                .isTrue();
        assertThat(file(FileState.PUBLISHED, Audience.PUBLIC, NOW).isShownTo(STRANGER, NOW))
                .isFalse();
        assertThat(file(FileState.PUBLISHED, Audience.PUBLIC, NOW).isShownTo(STAFF, NOW))
                .isTrue();
    }

    @Test
    void theUploaderIsKnown() {
        assertThat(file(FileState.PUBLISHED, Audience.PUBLIC, null).isUploadedBy(UPLOADER))
                .isTrue();
        assertThat(file(FileState.PUBLISHED, Audience.PUBLIC, null).isUploadedBy(new UserId(UUID.randomUUID())))
                .isFalse();
    }

    private static ServiceFile file(FileState state, Audience audience, @Nullable Instant expiresAt) {
        return new ServiceFile(
                new ServiceFileId(UUID.randomUUID()),
                "手順書",
                FileKind.MANUAL,
                "手順書.pdf",
                "application/pdf",
                10,
                new Readership(audience, List.of()),
                state,
                null,
                new Participant(UPLOADER, "責任者"),
                NOW,
                expiresAt);
    }
}
