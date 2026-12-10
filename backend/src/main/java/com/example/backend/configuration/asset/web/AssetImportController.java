package com.example.backend.configuration.asset.web;

import com.example.backend.configuration.asset.application.AssetImport;
import com.example.backend.configuration.asset.domain.AssetImportResult;
import com.example.backend.configuration.asset.domain.AssetImportRow;
import com.example.backend.configuration.asset.domain.ImportProblem;
import com.example.backend.platform.identity.application.SignedInUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assets/import")
class AssetImportController {

    static final int MAX_ATTRIBUTES = 50;

    record ImportBody(
            @NotNull @Size(max = AssetImport.MAX_ROWS) List<@NotNull @Valid Row> rows) {

        List<AssetImportRow> toRows() {
            return rows.stream().map(Row::toRow).toList();
        }
    }

    record Row(
            @NotNull String type,
            @NotNull String name,
            @NotNull String owner,
            @NotNull String company,
            @NotNull String organization,
            @NotNull @Size(max = MAX_ATTRIBUTES) Map<@NotNull String, @NotNull String> attributes) {

        AssetImportRow toRow() {
            return new AssetImportRow(type, name, owner, company, organization, attributes);
        }
    }

    record ProblemResponse(int row, ImportProblem problem) {}

    record ImportResponse(int rows, int imported, List<ProblemResponse> problems) {

        static ImportResponse of(AssetImportResult result) {
            return new ImportResponse(
                    result.rows(),
                    result.imported(),
                    result.problems().stream()
                            .map(problem -> new ProblemResponse(problem.row(), problem.problem()))
                            .toList());
        }
    }

    private final AssetImport assetImport;

    AssetImportController(AssetImport assetImport) {
        this.assetImport = assetImport;
    }

    @PostMapping("/check")
    ImportResponse check(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody ImportBody body) {
        return ImportResponse.of(assetImport.check(signedIn.user(), body.toRows()));
    }

    @PostMapping
    ImportResponse apply(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody ImportBody body) {
        return ImportResponse.of(assetImport.apply(signedIn.user(), body.toRows()));
    }
}
