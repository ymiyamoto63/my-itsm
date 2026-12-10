package com.example.backend.configuration.asset.domain;

import java.util.List;

public record AssetImportResult(int rows, int imported, List<RowProblem> problems) {

    public AssetImportResult {
        problems = List.copyOf(problems);
    }
}
