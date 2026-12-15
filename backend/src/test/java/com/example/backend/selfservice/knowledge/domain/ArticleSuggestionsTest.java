package com.example.backend.selfservice.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.platform.itservice.domain.Audience;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ArticleSuggestionsTest {

    private static final Instant NOW = Instant.parse("2026-11-28T00:00:00Z");

    private final Article vpn = article("VPN につながらないとき", "PC を再起動してください。", 0);
    private final Article password = article("パスワードを忘れたとき", "VPN とは別のパスワードです。", 1);
    private final Article printer = article("プリンターの設定", "用紙を補充します。", 2);

    @Test
    @Requirement(id = "R69-0-366")
    void suggestsArticlesSharingEnoughOfTheText() {
        assertThat(ArticleSuggestions.forText("VPNにつながらない", List.of(printer, password, vpn)))
                .containsExactly(vpn);
        assertThat(ArticleSuggestions.forText("ＶＰＮ が遅い", List.of(printer, vpn))).containsExactly(vpn);
        assertThat(ArticleSuggestions.forText("経費の精算", List.of(printer, password, vpn)))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-366")
    void ranksTitleMatchesAboveBodyMatchesThenNewerFirst() {
        Article olderVpn = article("VPN の設定", "手順", 5);
        assertThat(ArticleSuggestions.forText("vpn", List.of(password, olderVpn, vpn)))
                .containsExactly(vpn, olderVpn, password);
    }

    @Test
    @Requirement(id = "R69-0-366")
    void bodyMatchesBreakTiesBetweenTitles() {
        Article bare = article("VPN", "", 0);
        Article explained = article("VPN", "再起動します", 5);
        assertThat(ArticleSuggestions.forText("vpn 再起動", List.of(bare, explained)))
                .containsExactly(explained, bare);
    }

    @Test
    @Requirement(id = "R69-0-366")
    void needsTwoSharedPairsCoveringThirtyPercentOfTheText() {
        Article brief = article("ab cd", "ef", 0);
        assertThat(ArticleSuggestions.forText("ab", List.of(brief))).isEmpty();
        assertThat(ArticleSuggestions.forText("ab cd", List.of(brief))).containsExactly(brief);
        assertThat(ArticleSuggestions.forText("ab cd ef ghijklmn", List.of(brief)))
                .containsExactly(brief);
        assertThat(ArticleSuggestions.forText("ab cd ef ghijklmno", List.of(brief)))
                .isEmpty();
        assertThat(ArticleSuggestions.forText("a b c", List.of(article("a b c", "a b c", 0))))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-366")
    void suggestsAtMostThreePublishedArticles() {
        Article draft = new Article(
                new ArticleId(UUID.randomUUID()),
                "VPN 下書き",
                "",
                false,
                Audience.CONTRACTED,
                List.of(),
                NOW,
                new Feedback(0, 0),
                null);
        List<Article> many = List.of(
                draft,
                article("VPN 1", "", 1),
                article("VPN 2", "", 2),
                article("VPN 3", "", 3),
                article("VPN 4", "", 4));
        assertThat(ArticleSuggestions.forText("VPN", many))
                .extracting(Article::title)
                .containsExactly("VPN 1", "VPN 2", "VPN 3");
    }

    @Test
    @Requirement(id = "R69-0-366")
    void textIsLimited() {
        assertThat(ArticleSuggestions.forText("あ".repeat(255), List.of(vpn))).isEmpty();
        assertThatThrownBy(() -> ArticleSuggestions.forText("あ".repeat(256), List.of(vpn)))
                .isInstanceOf(InvalidInputException.class);
    }

    private static Article article(String title, String body, int hoursAgo) {
        return new Article(
                new ArticleId(UUID.randomUUID()),
                title,
                body,
                true,
                Audience.CONTRACTED,
                List.of(),
                NOW.minusSeconds(3600L * hoursAgo),
                new Feedback(0, 0),
                null);
    }
}
