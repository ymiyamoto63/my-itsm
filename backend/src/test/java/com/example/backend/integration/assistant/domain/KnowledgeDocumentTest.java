package com.example.backend.integration.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.selfservice.knowledge.domain.ArticleAudience;
import com.example.backend.selfservice.knowledge.domain.ArticleId;
import com.example.backend.selfservice.knowledge.domain.Feedback;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ActivityId;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.TestRequests;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class KnowledgeDocumentTest {

    private static final ItServiceId SERVICE = new ItServiceId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
    private static final ItServiceKey KEY = new ItServiceKey("NET");
    private static final DepartmentId OWNER = new DepartmentId(UUID.fromString("00000000-0000-0000-0000-0000000000d0"));
    private static final AudienceKey OWNERS = AudienceKey.department(OWNER);
    private static final CustomerScopeId COMPANY =
            new CustomerScopeId(CustomerScope.Kind.COMPANY, UUID.fromString("00000000-0000-0000-0000-00000000000c"));
    private static final CustomerScopeId ORGANIZATION = new CustomerScopeId(
            CustomerScope.Kind.ORGANIZATION, UUID.fromString("00000000-0000-0000-0000-00000000000a"));

    @Test
    void everyAudienceIsReadableByTheOwningDepartmentAndOnlyTheNamedReaders() {
        assertThat(document(ArticleAudience.PUBLIC, List.of()).audience())
                .containsExactlyInAnyOrder(AudienceKey.PUBLIC, OWNERS);
        assertThat(document(ArticleAudience.CONTRACTED, List.of()).audience())
                .containsExactlyInAnyOrder(AudienceKey.service(SERVICE), OWNERS);
        assertThat(document(ArticleAudience.CUSTOMERS, List.of(COMPANY, ORGANIZATION))
                        .audience())
                .extracting(AudienceKey::value)
                .containsExactlyInAnyOrder(
                        "SERVICE:00000000-0000-0000-0000-000000000001/COMPANY:00000000-0000-0000-0000-00000000000c",
                        "SERVICE:00000000-0000-0000-0000-000000000001/ORG:00000000-0000-0000-0000-00000000000a",
                        "DEPT:00000000-0000-0000-0000-0000000000d0");
        assertThat(document(ArticleAudience.STAFF, List.of()).audience()).containsExactly(OWNERS);
    }

    @Test
    void contractedArticlesOfAServiceOpenToEveryoneAreForEveryCustomer() {
        assertThat(KnowledgeDocument.of(SERVICE, KEY, true, OWNER, article(ArticleAudience.CONTRACTED, List.of(), "本文"))
                        .audience())
                .containsExactlyInAnyOrder(AudienceKey.CUSTOMERS, OWNERS);
    }

    @Test
    void aResolvedRequestIsReadOnlyByItsDepartmentAndKeepsItsConversation() {
        Participant alice = new Participant(new UserId(UUID.randomUUID()), "アリス");
        Participant agent = new Participant(new UserId(UUID.randomUUID()), "担当");
        ServiceRequest request = TestRequests.request(
                new RequestKey(KEY, 7),
                TestRequests.status(StatusCategory.RESOLVED),
                Priority.MEDIUM,
                alice,
                null,
                Instant.EPOCH);
        DepartmentId owner = new DepartmentId(UUID.fromString("00000000-0000-0000-0000-0000000000d1"));

        KnowledgeDocument document = KnowledgeDocument.ofResolved(
                request,
                List.of(
                        comment(alice, false, "まだ繋がらない", false),
                        comment(agent, true, "ルーターを再起動した", false),
                        comment(agent, true, "消したメモ", true),
                        comment(agent, true, "直りました", false),
                        new Activity(
                                new ActivityId(UUID.randomUUID()),
                                new Actor.Rule("自動で閉じる"),
                                new ActivityChange.Commented("規則のコメント", false, List.of(), List.of(), null, false),
                                Instant.EPOCH)),
                owner);

        assertThat(document.id()).isEqualTo("REQUEST:" + request.id().value());
        assertThat(document.title()).isEqualTo("NET-7 PC が動かない");
        assertThat(document.path()).isEqualTo("/requests/NET-7");
        assertThat(document.audience()).containsExactly(AudienceKey.department(owner));
        assertThat(document.published()).isTrue();
        assertThat(document.chunks())
                .containsExactly(String.join(
                        "\n\n",
                        "NET-7 PC が動かない",
                        "種類: 相談\n状態: RESOLVED",
                        "お客様: まだ繋がらない",
                        "担当者 (社内メモ): ルーターを再起動した",
                        "担当者: 直りました",
                        "自動化ルール 自動で閉じる: 規則のコメント"));
    }

    private static Activity comment(Participant author, boolean staff, String body, boolean deleted) {
        return new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(author, staff),
                new ActivityChange.Commented(body, staff && body.contains("ルーター"), List.of(), List.of(), null, deleted),
                Instant.EPOCH);
    }

    @Test
    void pointsAtTheArticleInThePortal() {
        Article article = article(ArticleAudience.PUBLIC, List.of(), "本文");
        KnowledgeDocument document = KnowledgeDocument.of(SERVICE, KEY, false, OWNER, article);

        assertThat(document.id()).isEqualTo("ARTICLE:" + article.id().value());
        assertThat(document.path())
                .isEqualTo("/portal/NET/articles/" + article.id().value());
        assertThat(document.title()).isEqualTo("VPN");
        assertThat(document.published()).isTrue();
    }

    @Test
    void splitsTheBodyAtParagraphsAndRepeatsTheTitleInEveryChunk() {
        assertThat(KnowledgeDocument.chunksOf("題", "一\n\n二")).containsExactly("題\n\n一\n\n二");
        String paragraph = "あ".repeat(600);
        assertThat(KnowledgeDocument.chunksOf("題", paragraph + "\n\n" + paragraph))
                .containsExactly("題\n\n" + paragraph, "題\n\n" + paragraph);
        assertThat(KnowledgeDocument.chunksOf("題", "い".repeat(KnowledgeDocument.CHUNK_LENGTH + 1)))
                .containsExactly("題\n\n" + "い".repeat(KnowledgeDocument.CHUNK_LENGTH), "題\n\nい");
        assertThat(KnowledgeDocument.chunksOf("題", "")).containsExactly("題\n\n");
        String half = "え".repeat((KnowledgeDocument.CHUNK_LENGTH - 2) / 2);
        assertThat(KnowledgeDocument.chunksOf("題", half + "\n\n" + half))
                .containsExactly("題\n\n" + half + "\n\n" + half);
        assertThat(KnowledgeDocument.chunksOf("題", half + "\n\n" + half + "え"))
                .containsExactly("題\n\n" + half, "題\n\n" + half + "え");
    }

    @Test
    void theDigestChangesWithAnythingTheAssistantReads() {
        Article article = article(ArticleAudience.CONTRACTED, List.of(), "本文");
        String digest =
                KnowledgeDocument.of(SERVICE, KEY, false, OWNER, article).digest();

        assertThat(KnowledgeDocument.of(SERVICE, KEY, false, OWNER, article).digest())
                .isEqualTo(digest);
        assertThat(KnowledgeDocument.of(SERVICE, KEY, false, OWNER, withAudience(article, ArticleAudience.STAFF))
                        .digest())
                .isNotEqualTo(digest);
        assertThat(KnowledgeDocument.of(
                                SERVICE,
                                KEY,
                                false,
                                new DepartmentId(UUID.fromString("00000000-0000-0000-0000-0000000000d2")),
                                article)
                        .digest())
                .isNotEqualTo(digest);
        assertThat(KnowledgeDocument.of(SERVICE, KEY, false, OWNER, withBody(article, "別の本文"))
                        .digest())
                .isNotEqualTo(digest);
        assertThat(KnowledgeDocument.of(SERVICE, new ItServiceKey("CLD"), false, OWNER, article)
                        .digest())
                .isNotEqualTo(digest);
    }

    private static KnowledgeDocument document(ArticleAudience audience, List<CustomerScopeId> customers) {
        return KnowledgeDocument.of(SERVICE, KEY, false, OWNER, article(audience, customers, "本文"));
    }

    private static Article article(ArticleAudience audience, List<CustomerScopeId> customers, String body) {
        return new Article(
                new ArticleId(UUID.fromString("00000000-0000-0000-0000-0000000000ff")),
                "VPN",
                body,
                true,
                audience,
                customers,
                Instant.EPOCH,
                new Feedback(0, 0),
                null);
    }

    private static Article withAudience(Article article, ArticleAudience audience) {
        return article(audience, article.customers(), article.body());
    }

    private static Article withBody(Article article, String body) {
        return article(article.audience(), article.customers(), body);
    }
}
