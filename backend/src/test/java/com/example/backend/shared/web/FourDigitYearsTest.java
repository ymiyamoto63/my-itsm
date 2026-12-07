package com.example.backend.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.core.convert.ConversionFailedException;
import org.springframework.format.support.DefaultFormattingConversionService;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.json.JsonMapper;

class FourDigitYearsTest {

    private final FourDigitYears fourDigitYears = new FourDigitYears();

    private DefaultFormattingConversionService parameters() {
        DefaultFormattingConversionService service = new DefaultFormattingConversionService(false);
        fourDigitYears.addFormatters(service);
        return service;
    }

    private JsonMapper bodies() {
        return JsonMapper.builder()
                .addModule(fourDigitYears.fourDigitYearsInBodies())
                .build();
    }

    @Test
    void parametersAcceptFourDigitYearsAndPrintThemBack() {
        DefaultFormattingConversionService service = parameters();

        assertThat(service.convert("9999-12-31", LocalDate.class)).isEqualTo(LocalDate.of(9999, 12, 31));
        assertThat(service.convert(LocalDate.of(2026, 12, 7), String.class)).isEqualTo("2026-12-07");
        assertThat(service.convert("0001-01-01T00:00:00Z", Instant.class))
                .isEqualTo(Instant.parse("0001-01-01T00:00:00Z"));
        assertThat(service.convert(Instant.parse("2026-12-07T01:02:03Z"), String.class))
                .isEqualTo("2026-12-07T01:02:03Z");
    }

    @Test
    void parametersRejectFiveDigitYears() {
        DefaultFormattingConversionService service = parameters();

        assertThatThrownBy(() -> service.convert("+10000-01-01", LocalDate.class))
                .isInstanceOf(ConversionFailedException.class);
        assertThatThrownBy(() -> service.convert("+10000-01-01T00:00:00Z", Instant.class))
                .isInstanceOf(ConversionFailedException.class);
    }

    @Test
    void bodiesRejectFiveDigitYears() {
        JsonMapper mapper = bodies();

        assertThat(mapper.readValue("\"9999-12-31\"", LocalDate.class)).isEqualTo(LocalDate.of(9999, 12, 31));
        assertThatThrownBy(() -> mapper.readValue("\"+10000-01-01\"", LocalDate.class))
                .isInstanceOf(InvalidFormatException.class);
        assertThatThrownBy(() -> mapper.readValue("\"+10000-01-01T00:00:00Z\"", Instant.class))
                .isInstanceOf(InvalidFormatException.class);
    }

    record Formatted(@JsonFormat(pattern = "yyyy/MM/dd") LocalDate day) {}

    @Test
    void bodiesKeepTheFormatOfTheField() {
        JsonMapper mapper = bodies();

        assertThat(mapper.readValue("{\"day\":\"2026/12/07\"}", Formatted.class).day())
                .isEqualTo(LocalDate.of(2026, 12, 7));
        assertThatThrownBy(() -> mapper.readValue("{\"day\":\"+10000/01/01\"}", Formatted.class))
                .isInstanceOf(InvalidFormatException.class);
    }
}
