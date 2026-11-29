package com.example.backend.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.ApprovalDecision;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.request.domain.StatusCategory;
import com.example.backend.request.domain.StatusLabel;
import com.example.backend.request.domain.TestRequests;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class RequestNoticesTest {

    private static final Participant ALICE = new Participant(new UserId(UUID.randomUUID()), "アリス");
    private static final Participant AGENT = new Participant(new UserId(UUID.randomUUID()), "担当者");
    private static final Participant ADMIN = new Participant(new UserId(UUID.randomUUID()), "管理者");
    private static final Participant BOB = new Participant(new UserId(UUID.randomUUID()), "ボブ");

    private final RequestNotices notices = new RequestNotices(URI.create("https://desk.example.com"));

    @Test
    void reporterHearsTheRequestWasReceived() {
        assertThat(notices.forSubmission(request(null))).singleElement().satisfies(notice -> {
            assertThat(notice.recipient()).isEqualTo(ALICE.id());
            assertThat(notice.subject()).isEqualTo("[IT-7] 依頼を受け付けました: PC が動かない");
            assertThat(notice.body())
                    .startsWith("アリス さん\n")
                    .contains("IT-7 PC が動かない\n")
                    .endsWith("https://desk.example.com/requests/IT-7\n");
        });
    }

    @Test
    void reporterHearsPublicRepliesFromOthers() {
        assertThat(notices.forActivity(request(AGENT), comment(AGENT, false)))
                .singleElement()
                .satisfies(notice -> {
                    assertThat(notice.recipient()).isEqualTo(ALICE.id());
                    assertThat(notice.subject()).isEqualTo("[IT-7] 担当者 さんから返信がありました");
                    assertThat(notice.body())
                            .startsWith("アリス さん\n")
                            .contains("\n本文\n")
                            .endsWith("https://desk.example.com/requests/IT-7\n");
                });
        assertThat(notices.forActivity(request(AGENT), comment(AGENT, true))).isEmpty();
    }

    @Test
    void reporterHearsRepliesFromRulesAsSupport() {
        Activity reply =
                new Activity(new Actor.Rule("受付の自動返信"), new ActivityChange.Commented("本文", false), Instant.EPOCH);
        assertThat(notices.forActivity(request(AGENT), reply)).singleElement().satisfies(notice -> {
            assertThat(notice.recipient()).isEqualTo(ALICE.id());
            assertThat(notice.subject()).isEqualTo("[IT-7] サポートから返信がありました");
            assertThat(notice.body()).contains("サポートから返信がありました。");
        });
    }

    @Test
    void assigneeHearsTheReportersReplies() {
        assertThat(notices.forActivity(request(AGENT), comment(ALICE, false)))
                .singleElement()
                .satisfies(notice -> {
                    assertThat(notice.recipient()).isEqualTo(AGENT.id());
                    assertThat(notice.subject()).isEqualTo("[IT-7] アリス さんから返信がありました");
                    assertThat(notice.body())
                            .startsWith("担当者 さん\n")
                            .contains("\n本文\n")
                            .endsWith("https://desk.example.com/queue/IT-7\n");
                });
        assertThat(notices.forActivity(request(null), comment(ALICE, false))).isEmpty();
        assertThat(notices.forActivity(request(ALICE), comment(ALICE, false))).isEmpty();
    }

    @Test
    void reporterHearsStatusChangesMadeByOthers() {
        assertThat(notices.forActivity(request(AGENT), statusChange(AGENT, "解決済み")))
                .singleElement()
                .satisfies(notice -> {
                    assertThat(notice.recipient()).isEqualTo(ALICE.id());
                    assertThat(notice.subject()).isEqualTo("[IT-7] ステータスが「解決済み」になりました");
                    assertThat(notice.body())
                            .startsWith("アリス さん\n")
                            .contains("依頼「PC が動かない」のステータスが「解決済み」になりました。")
                            .contains("5 段階で評価をお願いします。")
                            .endsWith("https://desk.example.com/requests/IT-7\n");
                });
        assertThat(notices.forActivity(request(AGENT), statusChange(AGENT, "対応中", StatusCategory.IN_PROGRESS)))
                .singleElement()
                .satisfies(notice -> assertThat(notice.body()).doesNotContain("評価"));
        assertThat(notices.forActivity(request(AGENT), statusChange(ALICE, "解決済み")))
                .isEmpty();
    }

    @Test
    void participantsHearRepliesAndStatusChangesLikeTheReporter() {
        ServiceRequest request = TestRequests.withParticipants(request(AGENT), List.of(BOB));

        assertThat(notices.forActivity(request, comment(AGENT, false)))
                .extracting(Notice::recipient)
                .containsExactly(ALICE.id(), BOB.id());
        assertThat(notices.forActivity(request, statusChange(AGENT, "解決済み")))
                .extracting(Notice::recipient)
                .containsExactly(ALICE.id(), BOB.id());
        assertThat(notices.forActivity(request, statusChange(BOB, "解決済み")))
                .extracting(Notice::recipient)
                .containsExactly(ALICE.id());
    }

    @Test
    void aParticipantsReplyReachesTheAssigneeAndTheOtherCustomers() {
        ServiceRequest request = TestRequests.withParticipants(request(AGENT), List.of(BOB));

        assertThat(notices.forActivity(request, comment(BOB, false)))
                .satisfiesExactly(
                        notice -> {
                            assertThat(notice.recipient()).isEqualTo(AGENT.id());
                            assertThat(notice.body()).contains("担当している依頼に ボブ さんから返信がありました。");
                        },
                        notice -> {
                            assertThat(notice.recipient()).isEqualTo(ALICE.id());
                            assertThat(notice.body()).contains("ボブ さんから返信がありました。");
                        });
        assertThat(notices.forActivity(request, comment(ALICE, false)))
                .extracting(Notice::recipient)
                .containsExactly(AGENT.id(), BOB.id());
    }

    @Test
    void newAssigneeHearsTheyWereAssignedBySomeoneElse() {
        assertThat(notices.forActivity(request(null), assign(ADMIN, AGENT)))
                .singleElement()
                .satisfies(notice -> {
                    assertThat(notice.recipient()).isEqualTo(AGENT.id());
                    assertThat(notice.subject()).isEqualTo("[IT-7] 担当者になりました: PC が動かない");
                    assertThat(notice.body())
                            .startsWith("担当者 さん\n")
                            .contains("依頼「PC が動かない」の担当者になりました。")
                            .endsWith("https://desk.example.com/queue/IT-7\n");
                });
        assertThat(notices.forActivity(request(null), assign(AGENT, AGENT))).isEmpty();
        assertThat(notices.forActivity(request(AGENT), assign(AGENT, null))).isEmpty();
    }

    @Test
    void priorityChangesAreNotMailed() {
        Activity change = new Activity(
                new Actor.Person(AGENT),
                new ActivityChange.PriorityChanged(Priority.MEDIUM, Priority.HIGH),
                Instant.EPOCH);

        assertThat(notices.forActivity(request(AGENT), change)).isEmpty();
    }

    @Test
    void approversAreAskedToDecide() {
        assertThat(notices.forApproval(request(null), List.of(AGENT, ADMIN)))
                .satisfiesExactly(
                        notice -> {
                            assertThat(notice.recipient()).isEqualTo(AGENT.id());
                            assertThat(notice.subject()).isEqualTo("[IT-7] 承認をお願いします: PC が動かない");
                            assertThat(notice.body())
                                    .startsWith("担当者 さん\n")
                                    .contains("アリス さんの依頼「PC が動かない」の承認をお願いします。")
                                    .endsWith("https://desk.example.com/requests/IT-7\n");
                        },
                        notice -> assertThat(notice.recipient()).isEqualTo(ADMIN.id()));
    }

    @Test
    void decisionsAreNotMailedOnTheirOwn() {
        Activity decision = new Activity(
                new Actor.Person(AGENT), new ActivityChange.ApprovalDecided(ApprovalDecision.APPROVED), Instant.EPOCH);

        assertThat(notices.forActivity(request(AGENT), decision)).isEmpty();
    }

    private static ServiceRequest request(@Nullable Participant assignee) {
        return TestRequests.request(
                new RequestKey(new ProjectKey("IT"), 7),
                TestRequests.status(StatusCategory.IN_PROGRESS),
                Priority.MEDIUM,
                ALICE,
                assignee,
                Instant.EPOCH);
    }

    private static Activity comment(Participant actor, boolean internal) {
        return new Activity(new Actor.Person(actor), new ActivityChange.Commented("本文", internal), Instant.EPOCH);
    }

    private static Activity statusChange(Participant actor, String to) {
        return statusChange(actor, to, StatusCategory.RESOLVED);
    }

    private static Activity statusChange(Participant actor, String to, StatusCategory category) {
        return new Activity(
                new Actor.Person(actor),
                new ActivityChange.StatusChanged(
                        TestRequests.label(StatusCategory.IN_PROGRESS), new StatusLabel(to, category)),
                Instant.EPOCH);
    }

    private static Activity assign(Participant actor, @Nullable Participant to) {
        return new Activity(new Actor.Person(actor), new ActivityChange.AssigneeChanged(null, to), Instant.EPOCH);
    }
}
