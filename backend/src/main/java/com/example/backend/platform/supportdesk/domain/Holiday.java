package com.example.backend.platform.supportdesk.domain;

import com.example.backend.shared.domain.Text;
import java.time.LocalDate;

public record Holiday(LocalDate date, String name) {

    public Holiday {
        name = Text.required(name, "holiday name", 100);
    }
}
