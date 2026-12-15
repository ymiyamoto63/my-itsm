package com.example.backend.servicedesk.commentedit;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ActivityId;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class CommentEditApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    @Autowired
    private RequestActivities activities;

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor other;
    private RequestPostProcessor alice;
    private String key = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("edit.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("edit.agent@example.com", "担当者", "AGENT");
        other = signedIn("edit.other@example.com", "別の担当者", "AGENT");
        alice = signedIn("edit.alice@example.com", "アリス", "CUSTOMER");
        String itService = "CE" + RUNS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itService, "name", "編集", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String typeId = read(
                post(
                        "/api/services/" + itService + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        key = read(
                post(
                        "/api/services/" + itService + "/requests",
                        Map.of("requestTypeId", typeId, "summary", "困っています", "details", "", "answers", Map.of()),
                        alice),
                "$.key");
    }

    @Test
    @Requirement(id = "R69-0-39", value = "スタッフは自分が書いたコメントを直せ、直したコメントには編集済みの印が付いてお客様にも見える")
    void theAuthorCorrectsAReplyAndEveryoneSeesItMarkedAsEdited() {
        comment("確認します", false, List.of(), other);
        String id = comment("お問い合わせありがとうござまいす", false, List.of(idOf("edit.other@example.com")), agent);

        assertThat(put(path(id), Map.of("body", "お問い合わせありがとうございます"), agent)).hasStatus(HttpStatus.NO_CONTENT);

        MvcTestResult seen = get("/api/requests/" + key + "/activity", agent);
        assertThat(seen).hasStatusOk();
        assertThat(seen).bodyJson().extractingPath("$[0].change.body").isEqualTo("確認します");
        assertThat(seen).bodyJson().extractingPath("$[0].change.editedAt").isNull();
        assertThat(seen).bodyJson().extractingPath("$[1].change.body").isEqualTo("お問い合わせありがとうございます");
        assertThat(seen).bodyJson().extractingPath("$[1].change.editedAt").isNotNull();
        assertThat(seen).bodyJson().extractingPath("$[1].change.deleted").isEqualTo(false);
        assertThat(seen)
                .bodyJson()
                .extractingPath("$[1].change.mentioned[0].displayName")
                .isEqualTo("別の担当者");
        assertThat(get("/api/requests/" + key + "/activity", alice))
                .bodyJson()
                .extractingPath("$[1].change.editedAt")
                .isNotNull();
        assertThat(put(path(id), Map.of("body", " "), agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-40", value = "コメントを直せるのは書いた本人だけ、消せるのは書いた本人と管理者だけで、消したコメントは本文を消して削除済みとして残る")
    void onlyTheAuthorEditsAndTheAuthorOrAnAdminDeletes() {
        String id = comment("社内のメモ", true);

        assertThat(put(path(id), Map.of("body", "書き換え"), other)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(path(id), Map.of("body", "書き換え"), admin)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(path(id), other)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(path(id), Map.of("body", "書き換え"), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(path(id), alice)).hasStatus(HttpStatus.FORBIDDEN);

        assertThat(delete(path(id), admin)).hasStatus(HttpStatus.NO_CONTENT);

        MvcTestResult seen = get("/api/requests/" + key + "/activity", agent);
        assertThat(seen).bodyJson().extractingPath("$[0].change.deleted").isEqualTo(true);
        assertThat(seen).bodyJson().extractingPath("$[0].change.body").isEqualTo("");
        assertThat(seen).bodyJson().extractingPath("$[0].change.editedAt").isNull();
        assertThat(put(path(id), Map.of("body", "復活"), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(path(id), agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-40")
    void theAuthorDeletesTheirOwnCommentAndOnlyCommentsCanBeChanged() {
        String id = comment("間違えて書いた", false);
        assertThat(delete(path(id), agent)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(put("/api/requests/" + key + "/priority", Map.of("priority", "HIGH"), agent))
                .hasStatusOk();
        String priorityChange = read(get("/api/requests/" + key + "/activity", agent), "$[1].change.type");
        assertThat(priorityChange).isEqualTo("PRIORITY_CHANGED");
        assertThat(delete(path(UUID.randomUUID().toString()), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/requests/NOPE-1/comments/" + id, agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-41", value = "古い画面のままの削除では、その後に直したコメントは消えず、メンションも残る")
    void aDeleteFromAStaleViewLeavesTheNewerCommentAndItsMentions() {
        String id = comment("確認します", false, List.of(idOf("edit.other@example.com")), agent);
        ActivityId activity = new ActivityId(UUID.fromString(id));
        ActivityChange.Commented before = (ActivityChange.Commented)
                activities.find(requestId(), activity).orElseThrow().change();
        assertThat(put(path(id), Map.of("body", "確認しています"), agent)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(activities.replaceComment(activity, before, before.removed()))
                .isFalse();
        assertThat(read(get("/api/requests/" + key + "/activity", agent), "$[0].change.body"))
                .isEqualTo("確認しています");
        assertThat(mentionsOf(id)).isEqualTo(1);

        assertThat(delete(path(id), agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mentionsOf(id)).isZero();
    }

    private RequestId requestId() {
        return new RequestId(jdbc.sql("""
                        SELECT r.id FROM service_requests r JOIN services s ON s.id = r.service_id
                        WHERE s.key || '-' || r.number = :key
                        """).param("key", key).query(UUID.class).single());
    }

    private long mentionsOf(String id) {
        return jdbc.sql("SELECT count(*) FROM activity_mentions WHERE activity_id = :id")
                .param("id", UUID.fromString(id))
                .query(Long.class)
                .single();
    }

    private String comment(String body, boolean internal) {
        return comment(body, internal, List.of(), agent);
    }

    private String comment(String body, boolean internal, List<String> mentionIds, RequestPostProcessor author) {
        MvcTestResult created = post(
                "/api/requests/" + key + "/comments",
                Map.of("body", body, "internal", internal, "attachmentIds", List.of(), "mentionIds", mentionIds),
                author);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.change.id");
    }

    private String path(String id) {
        return "/api/requests/" + key + "/comments/" + id;
    }
}
