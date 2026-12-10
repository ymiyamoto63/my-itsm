package com.example.backend.integration.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.shared.domain.SearchTerms;
import org.junit.jupiter.api.Test;

class AssistantToolsTest {

    @Test
    void excerptsTheTextAroundTheFirstMatch() {
        String text = "あ".repeat(1_000) + "VPN" + "い".repeat(5_000);

        String excerpt = AssistantTools.excerpt(text, new SearchTerms("vpn"));

        assertThat(excerpt)
                .startsWith("…" + "あ".repeat(AssistantTools.EXCERPT_LEAD) + "VPN")
                .endsWith("…")
                .hasSize(AssistantTools.TEXT_LIMIT + 2);
        assertThat(AssistantTools.excerpt("短い VPN", new SearchTerms("VPN"))).isEqualTo("短い VPN");
        assertThat(AssistantTools.excerpt("見つからない", new SearchTerms("VPN"))).isEqualTo("見つからない");
        assertThat(AssistantTools.excerpt("あ".repeat(1_000) + "ＶＰＮ", new SearchTerms("vpn")))
                .isEqualTo("…" + "あ".repeat(AssistantTools.EXCERPT_LEAD) + "VPN");
        assertThat(AssistantTools.excerpt("あ".repeat(1_000) + "VPN", new SearchTerms("手順 vpn")))
                .isEqualTo("…" + "あ".repeat(AssistantTools.EXCERPT_LEAD) + "VPN");
        assertThat(AssistantTools.excerpt("VPN" + "あ".repeat(1_000) + "手順", new SearchTerms("手順 vpn")))
                .startsWith("VPNあ");
    }
}
