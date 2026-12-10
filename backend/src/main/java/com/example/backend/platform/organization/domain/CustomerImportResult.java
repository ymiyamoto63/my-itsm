package com.example.backend.platform.organization.domain;

import java.util.List;

public record CustomerImportResult(
        int rows,
        int companies,
        int organizations,
        int invitations,
        int memberships,
        boolean imported,
        List<CustomerRowProblem> problems) {

    public CustomerImportResult {
        problems = List.copyOf(problems);
    }
}
