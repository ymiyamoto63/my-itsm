package com.example.backend.itsm.problem.web;

import com.example.backend.itsm.problem.application.ProblemDesk;
import com.example.backend.itsm.problem.domain.KnownError;
import com.example.backend.itsm.problem.domain.ProblemRecord;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.domain.SearchTerms;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ProblemRecordController {

    record ProblemRecordBody(
            @NotNull String rootCause,
            @NotNull String workaround,
            @NotNull Boolean knownError,
            @Nullable String fixChange) {

        static ProblemRecordBody of(ProblemRecord record) {
            RequestKey fixChange = record.fixChange();
            return new ProblemRecordBody(
                    record.rootCause(),
                    record.workaround(),
                    record.knownError(),
                    fixChange == null ? null : fixChange.value());
        }

        ProblemRecord toRecord() {
            return new ProblemRecord(
                    rootCause, workaround, knownError, fixChange == null ? null : RequestKey.parse(fixChange));
        }
    }

    record Status(String name, StatusCategory category) {}

    record RequestSummary(String key, String summary, Status status) {

        static @Nullable RequestSummary of(@Nullable ServiceRequest request) {
            return request == null
                    ? null
                    : new RequestSummary(
                            request.key().value(),
                            request.content().summary(),
                            new Status(request.status().name(), request.status().category()));
        }
    }

    record KnownErrorResponse(
            String key,
            String summary,
            Status status,
            String rootCause,
            String workaround,
            @Nullable RequestSummary fixChange) {

        static KnownErrorResponse of(KnownError knownError) {
            ServiceRequest problem = knownError.problem();
            return new KnownErrorResponse(
                    problem.key().value(),
                    problem.content().summary(),
                    new Status(problem.status().name(), problem.status().category()),
                    knownError.record().rootCause(),
                    knownError.record().workaround(),
                    RequestSummary.of(knownError.fixChange()));
        }
    }

    private final ProblemDesk desk;

    ProblemRecordController(ProblemDesk desk) {
        this.desk = desk;
    }

    @GetMapping("/api/requests/{key}/problem-record")
    ProblemRecordBody recordOf(@PathVariable String key) {
        return ProblemRecordBody.of(desk.recordOf(RequestKey.parse(key)));
    }

    @PutMapping("/api/requests/{key}/problem-record")
    ProblemRecordBody record(@PathVariable String key, @Valid @RequestBody ProblemRecordBody body) {
        return ProblemRecordBody.of(desk.record(RequestKey.parse(key), body.toRecord()));
    }

    @GetMapping("/api/known-errors")
    List<KnownErrorResponse> knownErrors(
            @AuthenticationPrincipal SignedInUser signedIn, @RequestParam(defaultValue = "") String q) {
        return desk.knownErrors(signedIn.user(), new SearchTerms(q)).stream()
                .map(KnownErrorResponse::of)
                .toList();
    }
}
