package com.example.backend.platform.supportdesk.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;

public record ShownWhen(int field, String option) {

    public ShownWhen {
        if (field < 0) {
            throw new InvalidInputException("a condition refers to an earlier field");
        }
        option = Text.required(option, "condition option", 100);
    }
}
