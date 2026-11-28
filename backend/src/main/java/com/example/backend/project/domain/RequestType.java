package com.example.backend.project.domain;

import com.example.backend.identity.domain.User;
import java.util.List;

public record RequestType(
        RequestTypeId id, String name, String description, WorkCategory workCategory, List<FormField> fields) {

    public RequestType {
        fields = List.copyOf(fields);
    }

    public boolean isOfferedTo(User viewer) {
        return viewer.role().isStaff() || workCategory.isOfferedToCustomers();
    }
}
