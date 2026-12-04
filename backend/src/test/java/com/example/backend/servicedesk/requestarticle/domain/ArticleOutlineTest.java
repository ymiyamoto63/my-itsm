package com.example.backend.servicedesk.requestarticle.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ArticleOutlineTest {

    @Test
    void longTextIsCutWithAnEllipsisAtTheLimit() {
        assertThat(ArticleOutline.shortened("あいう", 3)).isEqualTo("あいう");
        assertThat(ArticleOutline.shortened("あいうえ", 3)).isEqualTo("あい…");
    }
}
