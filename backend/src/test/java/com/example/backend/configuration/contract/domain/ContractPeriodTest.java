package com.example.backend.configuration.contract.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ContractPeriodTest {

    private static final LocalDate APRIL = LocalDate.of(2026, 4, 1);

    @Test
    @Requirement(id = "R69-0-312")
    void aContractEndsOnOrAfterItsStart() {
        assertThat(new ContractPeriod(APRIL, APRIL).text()).isEqualTo("2026-04-01 〜 2026-04-01");
        assertThat(new ContractPeriod(APRIL, null).text()).isEqualTo("2026-04-01 〜 ");
        assertThatThrownBy(() -> new ContractPeriod(APRIL, APRIL.minusDays(1)))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-294")
    void aContractOverlapsAReportPeriodThatShares1DayOrMore() {
        ContractPeriod april = new ContractPeriod(APRIL, APRIL.plusDays(29));
        LocalDate may = APRIL.plusDays(30);
        assertThat(april.overlaps(APRIL.minusDays(1), APRIL)).isTrue();
        assertThat(april.overlaps(APRIL.minusDays(2), APRIL.minusDays(1))).isFalse();
        assertThat(april.overlaps(may.minusDays(1), may)).isTrue();
        assertThat(april.overlaps(may, may.plusDays(1))).isFalse();
        assertThat(new ContractPeriod(APRIL, null).overlaps(may, may.plusDays(365)))
                .isTrue();
    }
}
