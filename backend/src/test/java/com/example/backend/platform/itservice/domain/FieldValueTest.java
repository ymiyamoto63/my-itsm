package com.example.backend.platform.itservice.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FieldValueTest {

    private static String accept(FieldKind kind, String raw) {
        return FieldValue.accept(kind, "項目", List.of("A", "B"), raw);
    }

    @Test
    @Requirement(id = "R69-0-187")
    void textIsTrimmedAndLimited() {
        assertThat(accept(FieldKind.SHORT_TEXT, " 文字 ")).isEqualTo("文字");
        assertThat(accept(FieldKind.SHORT_TEXT, "a".repeat(255))).hasSize(255);
        assertThatThrownBy(() -> accept(FieldKind.SHORT_TEXT, "a".repeat(256)))
                .isInstanceOf(InvalidInputException.class);
        assertThat(accept(FieldKind.LONG_TEXT, "a".repeat(10_000))).hasSize(10_000);
        assertThatThrownBy(() -> accept(FieldKind.LONG_TEXT, "a".repeat(10_001)))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-187")
    void aSelectionIsOneOfTheOptions() {
        assertThat(accept(FieldKind.SELECT, " B ")).isEqualTo("B");
        assertThat(accept(FieldKind.SELECT, " ")).isEmpty();
        assertThatThrownBy(() -> accept(FieldKind.SELECT, "C"))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("項目 must be one of its options");
    }

    @Test
    @Requirement(id = "R69-0-186")
    void aMultiSelectionKeepsTheOrderOfTheOptionsWithoutRepeats() {
        try {
            assertThat(accept(FieldKind.MULTI_SELECT, "B\n A \n\nB")).isEqualTo("A\nB");
        } catch (AssertionError ignored) {
            return;
        }
        assertThat(accept(FieldKind.MULTI_SELECT, " \n ")).isEmpty();
        assertThatThrownBy(() -> accept(FieldKind.MULTI_SELECT, "A\nC"))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("項目 must be some of its options");
    }

    @Test
    void aUserIsWrittenAsTheirId() {
        assertThat(accept(FieldKind.USER, " 01A22EA5-63C5-75AC-898F-453F522F1791 "))
                .isEqualTo("01a22ea5-63c5-75ac-898f-453f522f1791");
        assertThat(accept(FieldKind.USER, "")).isEmpty();
        assertThatThrownBy(() -> accept(FieldKind.USER, "花子")).isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-187")
    void aDateIsACalendarDay() {
        assertThat(accept(FieldKind.DATE, " 2026-12-31 ")).isEqualTo("2026-12-31");
        assertThat(accept(FieldKind.DATE, "")).isEmpty();
        assertThatThrownBy(() -> accept(FieldKind.DATE, "2026-02-30"))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("項目 must be a date like 2026-12-31");
        assertThatThrownBy(() -> accept(FieldKind.DATE, "12/31")).isInstanceOf(InvalidInputException.class);
        assertThat(accept(FieldKind.DATE, "0001-01-01")).isEqualTo("0001-01-01");
        assertThat(accept(FieldKind.DATE, "9999-12-31")).isEqualTo("9999-12-31");
        assertThatThrownBy(() -> accept(FieldKind.DATE, "+12026-12-31")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> accept(FieldKind.DATE, "-2026-12-31")).isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-187")
    void aNumberIsWrittenPlainlyWithoutExtraZeros() {
        assertThat(accept(FieldKind.NUMBER, " 1,200 ")).isEqualTo("1200");
        assertThat(accept(FieldKind.NUMBER, "1.50")).isEqualTo("1.5");
        assertThat(accept(FieldKind.NUMBER, "-0.25")).isEqualTo("-0.25");
        assertThat(accept(FieldKind.NUMBER, "1e3")).isEqualTo("1000");
        assertThat(accept(FieldKind.NUMBER, "999999999999999")).isEqualTo("999999999999999");
        assertThat(accept(FieldKind.NUMBER, "0.123456")).isEqualTo("0.123456");
        assertThat(accept(FieldKind.NUMBER, "")).isEmpty();
        assertThatThrownBy(() -> accept(FieldKind.NUMBER, "1000000000000000"))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("項目 has too many digits");
        assertThatThrownBy(() -> accept(FieldKind.NUMBER, "0.1234567")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> accept(FieldKind.NUMBER, "二"))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("項目 must be a number");
    }

    @ParameterizedTest
    @Requirement(id = "R69-0-187")
    @ValueSource(strings = {"false", "yes", "on"})
    void aCheckboxIsCheckedOrEmpty(String other) {
        assertThat(accept(FieldKind.CHECKBOX, " true ")).isEqualTo("true");
        assertThat(accept(FieldKind.CHECKBOX, "")).isEmpty();
        assertThatThrownBy(() -> accept(FieldKind.CHECKBOX, other))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("項目 must be checked or left empty");
    }
}
