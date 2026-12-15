package com.example.backend.alerting.alert.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import org.junit.jupiter.api.Test;

class IncomingAlertTest {

    @Test
    @Requirement(id = "R69-0-270")
    void monitoringPrioritiesMapOntoRequestPriorities() {
        List<Priority> mapped = List.of("P1", "p2", " P3 ", "P4", "P5", "highest", "LOW").stream()
                .map(priority ->
                        IncomingAlert.of("x", null, null, priority, false).priority())
                .toList();

        assertThat(mapped)
                .containsExactly(
                        Priority.HIGHEST,
                        Priority.HIGH,
                        Priority.MEDIUM,
                        Priority.LOW,
                        Priority.LOWEST,
                        Priority.HIGHEST,
                        Priority.LOW);
        assertThat(IncomingAlert.of("x", null, null, null, false).priority()).isEqualTo(Priority.MEDIUM);
        assertThatThrownBy(() -> IncomingAlert.of("x", null, null, "P0", false))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> IncomingAlert.of("x", null, null, "urgent", false))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void textIsTrimmedAndLimited() {
        IncomingAlert alert = IncomingAlert.of(" 落ちた ", null, "  ", null, false);

        assertThat(alert.message()).isEqualTo("落ちた");
        assertThat(alert.description()).isEmpty();
        assertThat(alert.alias()).isEmpty();
        assertThat(IncomingAlert.of("x", "y", " k ", null, true).alias()).contains("k");
        assertThat(IncomingAlert.of("あ".repeat(IncomingAlert.MESSAGE_LIMIT), null, null, null, false)
                        .message())
                .hasSize(IncomingAlert.MESSAGE_LIMIT);
        assertThatThrownBy(() -> IncomingAlert.of("あ".repeat(IncomingAlert.MESSAGE_LIMIT + 1), null, null, null, false))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> IncomingAlert.of("x", null, "  ", null, true))
                .isInstanceOf(InvalidInputException.class);
    }
}
