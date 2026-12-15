package com.example.backend.integration.digest.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class DigestLetterTest {

    private static final URI SITE = URI.create("https://itsm.example/");
    private static final LocalDate DAY = LocalDate.of(2026, 12, 14);

    @Test
    void noLetterWhenEverySectionIsEmpty() {
        assertThat(DigestLetter.of("一郎 さん", DAY, List.of(new DigestSection("自分の担当", List.of())), SITE))
                .isEmpty();
        assertThat(DigestLetter.of("一郎 さん", DAY, List.of(), SITE)).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-240", value = "毎朝のまとめは欄ごとに 30 件まで載せ、残りは件数だけを書き、該当する依頼の無い欄は載せない")
    void aLetterListsOnlyFilledSectionsAndCountsTheLinesItLeavesOut() {
        List<DigestLine> many = IntStream.rangeClosed(1, DigestSection.SHOWN_LINES + 2)
                .mapToObj(number -> new DigestLine(RequestKey.parse("NET-" + number), "依頼 " + number, SlaMark.NONE))
                .toList();
        DigestLine late = new DigestLine(RequestKey.parse("NET-99"), "遅れ", SlaMark.BREACHED);

        DigestLetter letter = DigestLetter.of(
                        "一郎 さん",
                        DAY,
                        List.of(
                                new DigestSection("SLA", List.of(late)),
                                new DigestSection("空", List.of()),
                                new DigestSection("自分の担当", many)),
                        SITE)
                .orElseThrow();

        assertThat(letter.subject()).isEqualTo("[未完了の依頼のまとめ] 12 月 14 日");
        assertThat(letter.body())
                .startsWith("一郎 さん\n\n12 月 14 日の朝の時点で")
                .contains("■ SLA (1 件)\n  [期限切れ] NET-99 遅れ\n    https://itsm.example/queue/NET-99\n")
                .contains("■ 自分の担当 (32 件)\n")
                .contains("NET-30 依頼 30")
                .doesNotContain("NET-31 ", "■ 空")
                .contains("  ほか 2 件\n")
                .endsWith("https://itsm.example/queue");
    }

    @Test
    @Requirement(id = "R69-0-240")
    void aSectionThatFitsHasNoRemainder() {
        List<DigestLine> exactly = IntStream.rangeClosed(1, DigestSection.SHOWN_LINES)
                .mapToObj(number -> new DigestLine(RequestKey.parse("NET-" + number), "依頼", SlaMark.AT_RISK))
                .toList();
        assertThat(DigestLetter.of("班", DAY, List.of(new DigestSection("担当", exactly)), SITE)
                        .orElseThrow()
                        .body())
                .contains("[期限間近] NET-30")
                .doesNotContain("ほか");
    }
}
