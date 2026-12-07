package com.example.backend.integration.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.identity.domain.UserId;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SyncPlanTest {

    private static final UserId USER = new UserId(UUID.randomUUID());
    private static final KnowledgeDocument KEPT = document("ARTICLE:kept", "本文");
    private static final KnowledgeDocument CHANGED = document("ARTICLE:changed", "新しい本文");
    private static final Entitlement PUBLIC = new Entitlement(USER, AudienceKey.PUBLIC, null);
    private static final Entitlement DEPARTMENT = new Entitlement(USER, new AudienceKey("DEPT:d1"), null);

    @Test
    void sendsOnlyTheDifference() {
        Entitlement extended = new Entitlement(USER, new AudienceKey("SERVICE:net"), LocalDate.of(2028, 3, 31));
        SyncPlan plan = SyncPlan.between(
                List.of(KEPT, CHANGED),
                List.of(PUBLIC, extended),
                Map.of(
                        KEPT.id(),
                        KEPT.digest(),
                        CHANGED.id(),
                        document(CHANGED.id(), "古い本文").digest(),
                        "ARTICLE:removed",
                        "digest"),
                List.of(PUBLIC, DEPARTMENT, new Entitlement(USER, extended.key(), LocalDate.of(2027, 3, 31))));

        assertThat(plan.revoked()).containsExactly(DEPARTMENT);
        assertThat(plan.removedDocuments()).containsExactly("ARTICLE:removed");
        assertThat(plan.changedDocuments()).containsExactly(CHANGED);
        assertThat(plan.granted()).containsExactly(extended);
        assertThat(plan.isEmpty()).isFalse();
    }

    @Test
    void isEmptyWhenNothingChanged() {
        SyncPlan plan =
                SyncPlan.between(List.of(KEPT), List.of(PUBLIC), Map.of(KEPT.id(), KEPT.digest()), List.of(PUBLIC));

        assertThat(plan.isEmpty()).isTrue();
        assertThat(new SyncPlan(List.of(PUBLIC), List.of(), List.of(), List.of()).isEmpty())
                .isFalse();
        assertThat(new SyncPlan(List.of(), List.of("ARTICLE:x"), List.of(), List.of()).isEmpty())
                .isFalse();
        assertThat(new SyncPlan(List.of(), List.of(), List.of(KEPT), List.of()).isEmpty())
                .isFalse();
        assertThat(new SyncPlan(List.of(), List.of(), List.of(), List.of(PUBLIC)).isEmpty())
                .isFalse();
    }

    private static KnowledgeDocument document(String id, String body) {
        return new KnowledgeDocument(
                id, "題", "/portal/NET/articles/x", Set.of(AudienceKey.PUBLIC), true, List.of(body));
    }
}
