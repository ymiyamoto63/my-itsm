package com.example.backend.servicedesk.requestimport.domain;

import java.util.List;

public record PastRequestImportResult(int rows, boolean imported, List<PastRequestRowProblem> problems) {

    public PastRequestImportResult {
        problems = List.copyOf(problems);
    }
}
