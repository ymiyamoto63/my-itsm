package com.example.backend.itsm.problem.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.shared.domain.InvalidInputException;
import org.junit.jupiter.api.Test;

class ProblemRecordTest {

    private static final String LONGEST = "a".repeat(ProblemRecord.MAX_LENGTH);
    private static final String TOO_LONG = LONGEST + "a";

    @Test
    void aRootCauseAndAWorkaroundFitInTheLimit() {
        assertThat(new ProblemRecord(LONGEST, LONGEST, true, null).rootCause()).hasSize(ProblemRecord.MAX_LENGTH);
        assertThatThrownBy(() -> new ProblemRecord(TOO_LONG, "", false, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new ProblemRecord("", TOO_LONG, false, null))
                .isInstanceOf(InvalidInputException.class);
    }
}
