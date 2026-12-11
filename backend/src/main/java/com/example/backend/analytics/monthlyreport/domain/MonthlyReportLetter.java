package com.example.backend.analytics.monthlyreport.domain;

import com.example.backend.analytics.report.domain.Availability;
import com.example.backend.analytics.report.domain.ContractReport;
import com.example.backend.analytics.report.domain.CustomerReport;
import com.example.backend.analytics.report.domain.ItServiceReport.SlaResult;
import com.example.backend.configuration.servicecatalog.domain.AvailabilityTarget;
import java.net.URI;
import java.time.YearMonth;
import java.util.stream.Collectors;

public record MonthlyReportLetter(String subject, String body) {

    public static MonthlyReportLetter of(String company, YearMonth month, CustomerReport report, URI link) {
        String shownMonth = month.getYear() + " 年 " + month.getMonthValue() + " 月";
        String contracts =
                report.contracts().stream().map(MonthlyReportLetter::section).collect(Collectors.joining("\n"));
        return new MonthlyReportLetter(
                "[月次の報告] " + company + " 様 " + shownMonth, """
                %s 様

                %s のご契約のサービスの報告です。

                %s
                詳しい内容と過去の月は、次のページで確かめられます。
                %s
                """.formatted(company, shownMonth, contracts, link));
    }

    private static String section(ContractReport contract) {
        StringBuilder text = new StringBuilder()
                .append("■ ")
                .append(contract.serviceName())
                .append(" (")
                .append(contract.planName())
                .append(" / ")
                .append(contract.party().name())
                .append(")\n")
                .append("  受け付けた依頼: ")
                .append(contract.created())
                .append(" 件 (うち完了 ")
                .append(contract.resolved())
                .append(" 件)\n");
        for (SlaResult sla : contract.sla()) {
            text.append("  ")
                    .append(sla.metric())
                    .append(": 達成 ")
                    .append(sla.met())
                    .append(" 件 / 未達 ")
                    .append(sla.breached())
                    .append(" 件\n");
        }
        Availability availability = contract.availability();
        if (availability != null) {
            text.append("  稼働率: ")
                    .append(availability.percent().toPlainString())
                    .append("%");
            AvailabilityTarget target = availability.target();
            if (target != null) {
                text.append(" (目標 ")
                        .append(target.percent().stripTrailingZeros().toPlainString())
                        .append("%)");
            }
            text.append(" 停止 ").append(availability.downMinutes()).append(" 分\n");
        }
        return text.toString();
    }
}
