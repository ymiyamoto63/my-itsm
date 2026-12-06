package com.example.backend.configuration.contract.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record ContractPeriod(LocalDate startsOn, @Nullable LocalDate endsOn) {

    public ContractPeriod {
        if (endsOn != null && endsOn.isBefore(startsOn)) {
            throw new InvalidInputException("a contract cannot end before it starts");
        }
    }

    public boolean overlaps(LocalDate first, LocalDate last) {
        return !startsOn.isAfter(last) && (endsOn == null || !endsOn.isBefore(first));
    }

    public String text() {
        return startsOn + " 〜 " + (endsOn == null ? "" : endsOn);
    }
}
