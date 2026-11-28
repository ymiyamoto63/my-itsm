package com.example.backend.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestContent;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.RequestStatus;
import com.example.backend.request.domain.ServiceRequest;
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
        assertThat(notices.forActivity(request(AGENT), statusChange(AGENT, RequestStatus.RESOLVED)))
                .singleElement()
                .satisfies(notice -> {
                    assertThat(notice.recipient()).isEqualTo(ALICE.id());
                    assertThat(notice.subject()).isEqualTo("[IT-7] ステータスが「解決済み」になりました");
                    assertThat(notice.body())
                            .startsWith("アリス さん\n")
                            .contains("依頼「PC が動かない」のステータスが「解決済み」になりました。")
                            .endsWith("https://desk.example.com/requests/IT-7\n");
                });
        assertThat(notices.forActivity(request(AGENT), statusChange(ALICE, RequestStatus.RESOLVED)))
                .isEmpty();
    }

    @Test
    void everyStatusHasAJapaneseLabel() {
        assertThat(List.of(RequestStatus.values()).stream()
                        .map(status -> notices.forActivity(request(AGENT), statusChange(AGENT, status))
                                .getFirst()
                                .subject()))
                .containsExactly(
                        "[IT-7] ステータスが「サポート待ち」になりました",
                        "[IT-7] ステータスが「対応中」になりました",
                        "[IT-7] ステータスが「お客様の返信待ち」になりました",
                        "[IT-7] ステータスが「解決済み」になりました",
                        "[IT-7] ステータスが「完了」になりました");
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
        Activity change =
                new Activity(AGENT, new ActivityChange.PriorityChanged(Priority.MEDIUM, Priority.HIGH), Instant.EPOCH);

        assertThat(notices.forActivity(request(AGENT), change)).isEmpty();
    }

    private static ServiceRequest request(@Nullable Participant assignee) {
        return new ServiceRequest(
                new RequestId(UUID.randomUUID()),
                new RequestKey(new ProjectKey("IT"), 7),
                "相談",
                new RequestContent("PC が動かない", "", List.of()),
                RequestStatus.IN_PROGRESS,
                Priority.MEDIUM,
                ALICE,
                assignee,
                null,
                Instant.EPOCH,
                Instant.EPOCH);
    }

    private static Activity comment(Participant actor, boolean internal) {
        return new Activity(actor, new ActivityChange.Commented("本文", internal), Instant.EPOCH);
    }

    private static Activity statusChange(Participant actor, RequestStatus to) {
        return new Activity(actor, new ActivityChange.StatusChanged(RequestStatus.IN_PROGRESS, to), Instant.EPOCH);
    }

    private static Activity assign(Participant actor, @Nullable Participant to) {
        return new Activity(actor, new ActivityChange.AssigneeChanged(null, to), Instant.EPOCH);
    }
}
