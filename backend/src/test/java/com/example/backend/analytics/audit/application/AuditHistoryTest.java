package com.example.backend.analytics.audit.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.analytics.audit.domain.AuditAction;
import com.example.backend.analytics.audit.domain.AuditArea;
import com.example.backend.analytics.audit.domain.AuditEntry;
import com.example.backend.analytics.audit.domain.AuditEntryId;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.SettingChange;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class AuditHistoryTest {

    private static final User ADMIN =
            new User(new UserId(UUID.randomUUID()), new EmailAddress("admin@example.com"), "管理者", Role.ADMIN);

    @Test
    @Requirement(id = "R69-0-280")
    void aFullPageWithNothingOlderHasNoNextPage() {
        StoredLog log = new StoredLog(AuditHistory.PAGE_SIZE);

        AuditPage page = new AuditHistory(log).page(null, null);

        assertThat(page.entries()).hasSize(AuditHistory.PAGE_SIZE);
        assertThat(page.next()).isNull();
        assertThat(log.askedFor).containsExactly(AuditAction.values());
        assertThat(log.askedLimit).isEqualTo(AuditHistory.PAGE_SIZE + 1);
    }

    @Test
    @Requirement(id = "R69-0-280")
    void olderEntriesContinueAfterTheLastOneShown() {
        StoredLog log = new StoredLog(AuditHistory.PAGE_SIZE + 1);
        AuditEntryId before = new AuditEntryId(UUID.randomUUID());

        AuditPage page = new AuditHistory(log).page(AuditArea.ASSETS, before);

        assertThat(page.entries()).hasSize(AuditHistory.PAGE_SIZE);
        assertThat(page.next()).isEqualTo(page.entries().getLast().id());
        assertThat(log.askedFor)
                .containsExactly(
                        AuditAction.ASSET_TYPE_CREATED, AuditAction.ASSET_TYPE_CHANGED, AuditAction.ASSET_TYPE_DELETED);
        assertThat(log.askedBefore).isEqualTo(before);
    }

    private static final class StoredLog implements AuditLog {

        private final int stored;
        private List<AuditAction> askedFor = List.of();
        private @Nullable AuditEntryId askedBefore;
        private int askedLimit;

        StoredLog(int stored) {
            this.stored = stored;
        }

        @Override
        public void record(User actor, AuditAction action, String subject, List<SettingChange> changes) {}

        @Override
        public List<AuditEntry> find(Collection<AuditAction> actions, @Nullable AuditEntryId before, int limit) {
            askedFor = new ArrayList<>(actions);
            askedBefore = before;
            askedLimit = limit;
            return IntStream.range(0, Math.min(stored, limit))
                    .mapToObj(i -> new AuditEntry(
                            new AuditEntryId(UUID.randomUUID()),
                            Instant.EPOCH,
                            ADMIN,
                            AuditAction.ASSISTANT_CHANGED,
                            "",
                            List.of()))
                    .toList();
        }
    }
}
