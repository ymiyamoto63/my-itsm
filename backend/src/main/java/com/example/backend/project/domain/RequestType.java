package com.example.backend.project.domain;

import java.util.List;

public record RequestType(RequestTypeId id, String name, String description, List<FormField> fields) {

    public RequestType {
        fields = List.copyOf(fields);
    }
}
