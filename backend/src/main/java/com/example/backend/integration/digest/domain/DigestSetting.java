package com.example.backend.integration.digest.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

public record DigestSetting(LocalTime sendAt, boolean assigned, boolean teamUnassigned, boolean sla) {

    public static final LocalTime DEFAULT_SEND_AT = LocalTime.of(8, 30);

    public DigestSetting {
        if (!assigned && !teamUnassigned && !sla) {
            throw new InvalidInputException("a digest includes at least one kind of request");
        }
        sendAt = sendAt.truncatedTo(ChronoUnit.MINUTES);
    }
}
