package com.example.backend.integration.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import java.util.List;
import org.junit.jupiter.api.Test;

class CitationTest {

    private static final List<SearchResult> RESULTS = List.of(
            new SearchResult(1, "ARTICLE:1", "VPN", "/portal/NET/articles/1"),
            new SearchResult(2, "ARTICLE:2", "パスワード", "/portal/SYS/articles/2"),
            new SearchResult(3, "ARTICLE:3", "外のサイト", "https://example.com/3"),
            new SearchResult(4, "ARTICLE:4", "別のホスト", "//example.com/4"));

    @Test
    @Requirement(id = "R69-0-222")
    void keepsOnlyTheSearchResultsTheAnswerCitesInTheOrderItCitesThem() {
        assertThat(Citation.of("パスワードを変えます [2]。VPN もつなぎ直します [1][2]", RESULTS))
                .containsExactly(
                        new Citation(2, "パスワード", "/portal/SYS/articles/2"),
                        new Citation(1, "VPN", "/portal/NET/articles/1"));
    }

    @Test
    @Requirement(id = "R69-0-222")
    void dropsNumbersTheSearchDidNotReturnAndLinksOutsideTheApp() {
        assertThat(Citation.of("[7] [3] [4]", RESULTS)).isEmpty();
        assertThat(Citation.of("根拠はありません", RESULTS)).isEmpty();
        assertThat(Citation.of("[1]", List.of())).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-222")
    void aNumberTheSearchReturnedTwiceCitesTheFirstResult() {
        assertThat(Citation.of(
                        "[1]",
                        List.of(
                                new SearchResult(1, "ARTICLE:1", "VPN", "/portal/NET/articles/1"),
                                new SearchResult(1, "ARTICLE:9", "あとの記事", "/portal/NET/articles/9"))))
                .containsExactly(new Citation(1, "VPN", "/portal/NET/articles/1"));
    }
}
