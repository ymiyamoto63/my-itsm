package com.example.backend.servicedesk.requestimport.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.requestimport.application.PastRequestImport;
import com.example.backend.servicedesk.requestimport.domain.PastRequestImportProblem;
import com.example.backend.servicedesk.requestimport.domain.PastRequestImportResult;
import com.example.backend.servicedesk.requestimport.domain.PastRequestRow;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/services/{key}/past-requests/import")
class PastRequestImportController {

    record ImportBody(
            @NotNull @Size(max = 100) String zone,
            @NotNull @Size(max = PastRequestImport.MAX_ROWS) List<@NotNull @Valid Row> rows) {

        List<PastRequestRow> toRows() {
            return rows.stream().map(Row::toRow).toList();
        }

        ZoneId toZone() {
            try {
                return ZoneId.of(zone);
            } catch (DateTimeException invalid) {
                throw new InvalidInputException("unknown time zone " + zone);
            }
        }
    }

    record Row(
            @NotNull String originalKey,
            @NotNull String summary,
            @NotNull String details,
            @Nullable UUID requestTypeId,
            @NotNull Priority priority,
            @NotNull String createdAt,
            @NotNull String closedAt,
            @NotNull String originalReporter,
            @NotNull String originalCustomer,
            @NotNull String originalAssignee,
            @NotNull String log) {

        PastRequestRow toRow() {
            return new PastRequestRow(
                    originalKey,
                    summary,
                    details,
                    requestTypeId == null ? null : new RequestTypeId(requestTypeId),
                    priority,
                    createdAt,
                    closedAt,
                    originalReporter,
                    originalCustomer,
                    originalAssignee,
                    log);
        }
    }

    record ProblemResponse(int row, PastRequestImportProblem problem) {}

    record ImportResponse(int rows, boolean imported, List<ProblemResponse> problems) {

        static ImportResponse of(PastRequestImportResult result) {
            return new ImportResponse(
                    result.rows(),
                    result.imported(),
                    result.problems().stream()
                            .map(problem -> new ProblemResponse(problem.row(), problem.problem()))
                            .toList());
        }
    }

    private final PastRequestImport pastRequestImport;

    PastRequestImportController(PastRequestImport pastRequestImport) {
        this.pastRequestImport = pastRequestImport;
    }

    @PostMapping("/check")
    ImportResponse check(@PathVariable String key, @Valid @RequestBody ImportBody body) {
        return ImportResponse.of(pastRequestImport.check(new ItServiceKey(key), body.toRows(), body.toZone()));
    }

    @PostMapping
    ImportResponse apply(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody ImportBody body) {
        return ImportResponse.of(
                pastRequestImport.apply(new ItServiceKey(key), body.toRows(), body.toZone(), signedIn.user()));
    }
}
