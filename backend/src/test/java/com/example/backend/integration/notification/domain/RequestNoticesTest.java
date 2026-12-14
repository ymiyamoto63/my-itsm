package com.example.backend.integration.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.StatusLabel;
import com.example.backend.servicedesk.delegation.domain.ApprovalDelegation;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ActivityId;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.ApprovalDecision;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.ReplyReview;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.TestRequests;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class RequestNoticesTest {

    private static final Participant ALICE = new Participant(new UserId(UUID.randomUUID()), "アリス");
    private static final Participant AGENT = new Participant(new UserId(UUID.randomUUID()), "担当者");
    private static final Participant ADMIN = new Participant(new UserId(UUID.randomUUID()), "管理者");
    private static final Participant BOB = new Participant(new UserId(UUID.randomUUID()), "ボブ");

    private static final CustomerTemplates STANDARD = new CustomerTemplates(Map.of());

    private final RequestNotices notices = new RequestNotices(URI.create("https://desk.example.com/"));

    @Test
    @Requirement(id = "R69-0-259")
    void reporterHearsTheRequestWasReceived() {
        assertThat(notices.forSubmission(request(null), STANDARD))
                .singleElement()
                .satisfies(notice -> {
                    assertThat(notice.recipient()).isEqualTo(ALICE.id());
                    assertThat(notice.subject()).isEqualTo("[IT-7] 依頼を受け付けました: PC が動かない");
                    assertThat(notice.body())
                            .startsWith("アリス さん\n")
                            .contains("IT-7 PC が動かない\n")
                            .endsWith("https://desk.example.com/requests/IT-7\n");
                });
    }

    @Test
    @Requirement(id = "R69-0-259")
    void reporterHearsPublicRepliesFromOthers() {
        assertThat(notices.forActivity(request(AGENT), comment(AGENT, false), STANDARD))
                .singleElement()
                .satisfies(notice -> {
                    assertThat(notice.recipient()).isEqualTo(ALICE.id());
                    assertThat(notice.subject()).isEqualTo("[IT-7] 担当者 さんから返信がありました");
                    assertThat(notice.body())
                            .startsWith("アリス さん\n")
                            .contains("\n本文\n")
                            .endsWith("https://desk.example.com/requests/IT-7\n");
                });
        assertThat(notices.forActivity(request(AGENT), comment(AGENT, true), STANDARD))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-259")
    void repliesNameTheirAttachments() {
        List<Attachment> files = List.of(file("画面.png"), file("ログ.txt"));
        Activity withText = new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(AGENT, true),
                new ActivityChange.Commented("見てください", false, files),
                Instant.EPOCH);
        Activity filesOnly = new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(ALICE, false),
                new ActivityChange.Commented("", false, files),
                Instant.EPOCH);

        assertThat(notices.forActivity(request(AGENT), withText, STANDARD))
                .singleElement()
                .satisfies(notice -> assertThat(notice.body()).contains("\n見てください\n\n添付ファイル: 画面.png、ログ.txt\n"));
        assertThat(notices.forActivity(request(AGENT), filesOnly, STANDARD))
                .singleElement()
                .satisfies(notice -> assertThat(notice.body()).contains("\n添付ファイル: 画面.png、ログ.txt\n"));
    }

    private static Attachment file(String name) {
        return new Attachment(new AttachmentId(UUID.randomUUID()), name, "text/plain", 1);
    }

    @Test
    @Requirement(id = "R69-0-259")
    void reporterHearsRepliesFromRulesAsSupport() {
        Activity reply = new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Rule("受付の自動返信"),
                new ActivityChange.Commented("本文", false),
                Instant.EPOCH);
        assertThat(notices.forActivity(request(AGENT), reply, STANDARD))
                .singleElement()
                .satisfies(notice -> {
                    assertThat(notice.recipient()).isEqualTo(ALICE.id());
                    assertThat(notice.subject()).isEqualTo("[IT-7] サポートから返信がありました");
                    assertThat(notice.body()).contains("サポートから返信がありました。");
                });
    }

    @Test
    @Requirement(id = "R69-0-260")
    void assigneeHearsTheReportersReplies() {
        assertThat(notices.forActivity(request(AGENT), comment(ALICE, false), STANDARD))
                .singleElement()
                .satisfies(notice -> {
                    assertThat(notice.recipient()).isEqualTo(AGENT.id());
                    assertThat(notice.subject()).isEqualTo("[IT-7] アリス さんから返信がありました");
                    assertThat(notice.body())
                            .startsWith("担当者 さん\n")
                            .contains("\n本文\n")
                            .endsWith("https://desk.example.com/queue/IT-7\n");
                });
        assertThat(notices.forActivity(request(null), comment(ALICE, false), STANDARD))
                .isEmpty();
        assertThat(notices.forActivity(request(ALICE), comment(ALICE, false), STANDARD))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-259")
    void reporterHearsStatusChangesMadeByOthers() {
        assertThat(notices.forActivity(request(AGENT), statusChange(AGENT, "解決済み"), STANDARD))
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
        assertThat(notices.forActivity(
                        request(AGENT), statusChange(AGENT, "対応中", StatusCategory.IN_PROGRESS), STANDARD))
                .singleElement()
                .satisfies(notice -> assertThat(notice.body()).doesNotContain("評価"));
        assertThat(notices.forActivity(request(AGENT), statusChange(ALICE, "解決済み"), STANDARD))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-259")
    void participantsHearRepliesAndStatusChangesLikeTheReporter() {
        ServiceRequest request = TestRequests.withParticipants(request(AGENT), List.of(BOB));

        assertThat(notices.forActivity(request, comment(AGENT, false), STANDARD))
                .extracting(Notice::recipient)
                .containsExactly(ALICE.id(), BOB.id());
        assertThat(notices.forActivity(request, statusChange(AGENT, "解決済み"), STANDARD))
                .extracting(Notice::recipient)
                .containsExactly(ALICE.id(), BOB.id());
        assertThat(notices.forActivity(request, statusChange(BOB, "解決済み"), STANDARD))
                .extracting(Notice::recipient)
                .containsExactly(ALICE.id());
    }

    @Test
    @Requirement(id = "R69-0-260")
    void aParticipantsReplyReachesTheAssigneeAndTheOtherCustomers() {
        ServiceRequest request = TestRequests.withParticipants(request(AGENT), List.of(BOB));

        assertThat(notices.forActivity(request, comment(BOB, false), STANDARD))
                .satisfiesExactly(
                        notice -> {
                            assertThat(notice.recipient()).isEqualTo(AGENT.id());
                            assertThat(notice.body()).contains("担当している依頼に ボブ さんから返信がありました。");
                        },
                        notice -> {
                            assertThat(notice.recipient()).isEqualTo(ALICE.id());
                            assertThat(notice.body()).contains("ボブ さんから返信がありました。");
                        });
        assertThat(notices.forActivity(request, comment(ALICE, false), STANDARD))
                .extracting(Notice::recipient)
                .containsExactly(AGENT.id(), BOB.id());
    }

    @Test
    @Requirement(id = "R69-0-260")
    void newAssigneeHearsTheyWereAssignedBySomeoneElse() {
        assertThat(notices.forActivity(request(null), assign(ADMIN, AGENT), STANDARD))
                .singleElement()
                .satisfies(notice -> {
                    assertThat(notice.recipient()).isEqualTo(AGENT.id());
                    assertThat(notice.subject()).isEqualTo("[IT-7] 担当者になりました: PC が動かない");
                    assertThat(notice.body())
                            .startsWith("担当者 さん\n")
                            .contains("依頼「PC が動かない」の担当者になりました。")
                            .endsWith("https://desk.example.com/queue/IT-7\n");
                });
        assertThat(notices.forActivity(request(null), assign(AGENT, AGENT), STANDARD))
                .isEmpty();
        assertThat(notices.forActivity(request(AGENT), assign(AGENT, null), STANDARD))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-261", value = "優先度の変更と承認の結果はメールで知らせない")
    void priorityChangesAreNotMailed() {
        Activity change = new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(AGENT, true),
                new ActivityChange.PriorityChanged(Priority.MEDIUM, Priority.HIGH),
                Instant.EPOCH);

        assertThat(notices.forActivity(request(AGENT), change, STANDARD)).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-262", value = "承認者と代理人には承認の依頼を、回答を承認する人には回答の本文を、却下された回答を書いた人には却下した人と理由をメールで知らせる")
    void approversAreAskedToDecide() {
        assertThat(notices.forApproval(
                        request(null),
                        List.of(AGENT, ADMIN),
                        List.of(
                                new ApprovalDelegation(ADMIN.id(), BOB),
                                new ApprovalDelegation(new UserId(UUID.randomUUID()), ALICE))))
                .satisfiesExactly(
                        notice -> {
                            assertThat(notice.recipient()).isEqualTo(AGENT.id());
                            assertThat(notice.subject()).isEqualTo("[IT-7] 承認をお願いします: PC が動かない");
                            assertThat(notice.body())
                                    .startsWith("担当者 さん\n")
                                    .contains("アリス さんの依頼「PC が動かない」の承認をお願いします。")
                                    .endsWith("https://desk.example.com/requests/IT-7\n");
                        },
                        notice -> assertThat(notice.recipient()).isEqualTo(ADMIN.id()),
                        notice -> {
                            assertThat(notice.recipient()).isEqualTo(BOB.id());
                            assertThat(notice.subject()).isEqualTo("[IT-7] 承認をお願いします: PC が動かない");
                            assertThat(notice.body())
                                    .startsWith("ボブ さん\n")
                                    .contains("管理者 さんの代理として、アリス さんの依頼「PC が動かない」の承認をお願いします。")
                                    .endsWith("https://desk.example.com/requests/IT-7\n");
                        });
    }

    @Test
    @Requirement(id = "R69-0-262")
    void approversOfAHeldReplyReadTheReplyInTheMail() {
        assertThat(notices.forReplyApproval(request(AGENT), comment(AGENT, false), List.of(ADMIN)))
                .singleElement()
                .satisfies(notice -> {
                    assertThat(notice.recipient()).isEqualTo(ADMIN.id());
                    assertThat(notice.subject()).isEqualTo("[IT-7] 回答の承認をお願いします: PC が動かない");
                    assertThat(notice.body())
                            .startsWith("管理者 さん\n")
                            .contains("担当者 さんが依頼「PC が動かない」への回答の承認を求めています。")
                            .contains("\n本文\n");
                });
    }

    @Test
    @Requirement(id = "R69-0-262")
    void theAuthorOfADeclinedReplyHearsWhoDeclinedItAndWhy() {
        Activity declined = new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(AGENT, true),
                new ActivityChange.Commented(
                        "本文", false, List.of(), List.of(), null, false, ReplyReview.declinedBy(ADMIN, "手順が足りない")),
                Instant.EPOCH);

        assertThat(notices.forDeclinedReply(request(AGENT), declined))
                .singleElement()
                .satisfies(notice -> {
                    assertThat(notice.recipient()).isEqualTo(AGENT.id());
                    assertThat(notice.body()).contains("あなたの回答を、管理者 さんが却下しました。").contains("理由: 手順が足りない");
                });
        assertThat(notices.forDeclinedReply(request(AGENT), comment(AGENT, false)))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-261")
    void decisionsAreNotMailedOnTheirOwn() {
        Activity decision = new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(AGENT, true),
                new ActivityChange.ApprovalDecided(ApprovalDecision.APPROVED, null),
                Instant.EPOCH);

        assertThat(notices.forActivity(request(AGENT), decision, STANDARD)).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-263")
    void customersGetTheItServicesOwnWordingAndNothingForATurnedOffEvent() {
        CustomerTemplates templates = new CustomerTemplates(Map.of(
                CustomerEvent.SUBMITTED,
                new NoticeTemplate(true, "受付 {{summary}}", "{{name}} 様 {{key}} {{link}}"),
                CustomerEvent.STATUS_CHANGED,
                new NoticeTemplate(false, "変更", "{{status}}")));

        assertThat(notices.forSubmission(request(null), templates))
                .singleElement()
                .satisfies(notice -> {
                    assertThat(notice.subject()).isEqualTo("[IT-7] 受付 PC が動かない");
                    assertThat(notice.body()).isEqualTo("アリス 様 IT-7 https://desk.example.com/requests/IT-7");
                });
        assertThat(notices.forActivity(request(AGENT), statusChange(AGENT, "解決済み"), templates))
                .isEmpty();
        assertThat(notices.forActivity(request(AGENT), comment(AGENT, false), templates))
                .singleElement()
                .satisfies(notice -> assertThat(notice.subject()).isEqualTo("[IT-7] 担当者 さんから返信がありました"));
    }

    @Test
    @Requirement(id = "R69-0-260")
    void turningCustomerRepliesOffStillTellsTheAssignee() {
        NoticeTemplate standard = CustomerEvent.REPLIED.standard();
        CustomerTemplates templates = new CustomerTemplates(
                Map.of(CustomerEvent.REPLIED, new NoticeTemplate(false, standard.subject(), standard.body())));

        assertThat(notices.forActivity(request(AGENT), comment(ALICE, false), templates))
                .singleElement()
                .satisfies(notice -> assertThat(notice.recipient()).isEqualTo(AGENT.id()));
        assertThat(notices.forActivity(request(AGENT), comment(AGENT, false), templates))
                .isEmpty();
    }

    private static ServiceRequest request(@Nullable Participant assignee) {
        return TestRequests.request(
                new RequestKey(new ItServiceKey("IT"), 7),
                TestRequests.status(StatusCategory.IN_PROGRESS),
                Priority.MEDIUM,
                ALICE,
                assignee,
                Instant.EPOCH);
    }

    private static Activity comment(Participant actor, boolean internal) {
        return new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(actor, actor.equals(AGENT) || actor.equals(ADMIN)),
                new ActivityChange.Commented("本文", internal),
                Instant.EPOCH);
    }

    private static Activity statusChange(Participant actor, String to) {
        return statusChange(actor, to, StatusCategory.RESOLVED);
    }

    private static Activity statusChange(Participant actor, String to, StatusCategory category) {
        return new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(actor, actor.equals(AGENT) || actor.equals(ADMIN)),
                new ActivityChange.StatusChanged(
                        TestRequests.label(StatusCategory.IN_PROGRESS), new StatusLabel(to, category)),
                Instant.EPOCH);
    }

    private static Activity assign(Participant actor, @Nullable Participant to) {
        return new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(actor, actor.equals(AGENT) || actor.equals(ADMIN)),
                new ActivityChange.AssigneeChanged(null, to),
                Instant.EPOCH);
    }
}
