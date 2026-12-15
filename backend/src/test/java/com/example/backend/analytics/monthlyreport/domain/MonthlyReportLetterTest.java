package com.example.backend.analytics.monthlyreport.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.analytics.report.domain.Availability;
import com.example.backend.analytics.report.domain.ContractReport;
import com.example.backend.analytics.report.domain.CustomerReport;
import com.example.backend.analytics.report.domain.ItServiceReport.SlaResult;
import com.example.backend.analytics.report.domain.ReportPeriod;
import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.configuration.servicecatalog.domain.AvailabilityTarget;
import com.example.backend.platform.organization.domain.CustomerScope;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class MonthlyReportLetterTest {

    private static final YearMonth MONTH = YearMonth.of(2026, 11);
    private static final URI LINK = URI.create("https://desk.example.com/my-report?month=2026-11");

    @Test
    @Requirement(id = "R69-0-287")
    void theLetterListsEachContractWithItsRequestsSlaAndAvailability() {
        MonthlyReportLetter letter = MonthlyReportLetter.of(
                "東西物産",
                MONTH,
                report(
                        contract(
                                "回線",
                                new Availability(
                                        Duration.ofDays(30),
                                        Duration.ofMinutes(9).plusSeconds(1),
                                        new AvailabilityTarget(new BigDecimal("99.900")))),
                        contract("メール", new Availability(Duration.ofDays(30), Duration.ZERO, null)),
                        contract("相談", null)),
                LINK);

        assertThat(letter.subject()).isEqualTo("[月次の報告] 東西物産 様 2026 年 11 月");
        assertThat(letter.body()).isEqualTo("""
                東西物産 様

                2026 年 11 月 のご契約のサービスの報告です。

                ■ 回線 (標準 / 本社)
                  受け付けた依頼: 3 件 (うち完了 2 件)
                  最初の返信: 達成 2 件 / 未達 1 件
                  稼働率: 99.979% (目標 99.9%) 停止 10 分

                ■ メール (標準 / 本社)
                  受け付けた依頼: 3 件 (うち完了 2 件)
                  最初の返信: 達成 2 件 / 未達 1 件
                  稼働率: 100.000% 停止 0 分

                ■ 相談 (標準 / 本社)
                  受け付けた依頼: 3 件 (うち完了 2 件)
                  最初の返信: 達成 2 件 / 未達 1 件

                詳しい内容と過去の月は、次のページで確かめられます。
                https://desk.example.com/my-report?month=2026-11
                """);
    }

    private static CustomerReport report(ContractReport... contracts) {
        return new CustomerReport(new ReportPeriod(MONTH.atDay(1), MONTH.atEndOfMonth()), List.of(contracts));
    }

    private static ContractReport contract(String service, @Nullable Availability availability) {
        return new ContractReport(
                new ContractId(UUID.randomUUID()),
                service,
                new CustomerScope(CustomerScope.Kind.COMPANY, UUID.randomUUID(), "本社"),
                "標準",
                3,
                2,
                List.of(new SlaResult("最初の返信", 2, 1)),
                List.of(),
                availability);
    }
}
