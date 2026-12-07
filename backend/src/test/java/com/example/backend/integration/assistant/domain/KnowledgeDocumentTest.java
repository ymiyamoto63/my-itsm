package com.example.backend.integration.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.selfservice.knowledge.domain.ArticleAudience;
import com.example.backend.selfservice.knowledge.domain.ArticleId;
import com.example.backend.selfservice.knowledge.domain.Feedback;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class KnowledgeDocumentTest {

    private static final ItServiceId SERVICE = new ItServiceId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
    private static final ItServiceKey KEY = new ItServiceKey("NET");
    private static final CustomerScopeId COMPANY =
            new CustomerScopeId(CustomerScope.Kind.COMPANY, UUID.fromString("00000000-0000-0000-0000-00000000000c"));
    private static final CustomerScopeId ORGANIZATION = new CustomerScopeId(
            CustomerScope.Kind.ORGANIZATION, UUID.fromString("00000000-0000-0000-0000-00000000000a"));

    @Test
    void everyAudienceIsReadableByStaffAndOnlyTheNamedReaders() {
        assertThat(document(ArticleAudience.PUBLIC, List.of()).audience())
                .containsExactlyInAnyOrder(AudienceKey.PUBLIC, AudienceKey.STAFF);
        assertThat(document(ArticleAudience.CONTRACTED, List.of()).audience())
                .containsExactlyInAnyOrder(AudienceKey.service(SERVICE), AudienceKey.STAFF);
        assertThat(document(ArticleAudience.CUSTOMERS, List.of(COMPANY, ORGANIZATION))
                        .audience())
                .extracting(AudienceKey::value)
                .containsExactlyInAnyOrder(
                        "SERVICE:00000000-0000-0000-0000-000000000001/COMPANY:00000000-0000-0000-0000-00000000000c",
                        "SERVICE:00000000-0000-0000-0000-000000000001/ORG:00000000-0000-0000-0000-00000000000a",
                        "STAFF");
        assertThat(document(ArticleAudience.STAFF, List.of()).audience()).containsExactly(AudienceKey.STAFF);
    }

    @Test
    void contractedArticlesOfAServiceOpenToEveryoneArePublic() {
        assertThat(KnowledgeDocument.of(SERVICE, KEY, true, article(ArticleAudience.CONTRACTED, List.of(), "本文"))
                        .audience())
                .containsExactlyInAnyOrder(AudienceKey.PUBLIC, AudienceKey.STAFF);
    }

    @Test
    void pointsAtTheArticleInThePortal() {
        Article article = article(ArticleAudience.PUBLIC, List.of(), "本文");
        KnowledgeDocument document = KnowledgeDocument.of(SERVICE, KEY, false, article);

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
        String digest = KnowledgeDocument.of(SERVICE, KEY, false, article).digest();

        assertThat(KnowledgeDocument.of(SERVICE, KEY, false, article).digest()).isEqualTo(digest);
        assertThat(KnowledgeDocument.of(SERVICE, KEY, false, withAudience(article, ArticleAudience.STAFF))
                        .digest())
                .isNotEqualTo(digest);
        assertThat(KnowledgeDocument.of(SERVICE, KEY, false, withBody(article, "別の本文"))
                        .digest())
                .isNotEqualTo(digest);
        assertThat(KnowledgeDocument.of(SERVICE, new ItServiceKey("CLD"), false, article)
                        .digest())
                .isNotEqualTo(digest);
    }

    private static KnowledgeDocument document(ArticleAudience audience, List<CustomerScopeId> customers) {
        return KnowledgeDocument.of(SERVICE, KEY, false, article(audience, customers, "本文"));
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
