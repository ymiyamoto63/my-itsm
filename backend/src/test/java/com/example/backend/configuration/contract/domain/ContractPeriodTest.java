package com.example.backend.configuration.contract.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ContractPeriodTest {

    private static final LocalDate APRIL = LocalDate.of(2026, 4, 1);

    @Test
    void aContractEndsOnOrAfterItsStart() {
        assertThat(new ContractPeriod(APRIL, APRIL).text()).isEqualTo("2026-04-01 〜 2026-04-01");
        assertThat(new ContractPeriod(APRIL, null).text()).isEqualTo("2026-04-01 〜 ");
        assertThatThrownBy(() -> new ContractPeriod(APRIL, APRIL.minusDays(1)))
                .isInstanceOf(InvalidInputException.class);
    }
}
