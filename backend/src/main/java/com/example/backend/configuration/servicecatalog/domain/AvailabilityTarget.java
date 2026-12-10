package com.example.backend.configuration.servicecatalog.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.math.BigDecimal;

public record AvailabilityTarget(BigDecimal percent) {

    public static final int SCALE = 3;

    public AvailabilityTarget {
        if (percent.signum() <= 0 || percent.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new InvalidInputException("an availability target is above 0 and at most 100 percent");
        }
        if (percent.stripTrailingZeros().scale() > SCALE) {
            throw new InvalidInputException("an availability target has at most " + SCALE + " decimal places");
        }
        percent = percent.setScale(SCALE);
    }
}
