package com.example.backend.itsm.change.web;

import com.example.backend.itsm.change.application.ChangeDesk;
import com.example.backend.itsm.change.domain.ChangePlan;
import com.example.backend.itsm.change.domain.ChangeRecord;
import com.example.backend.itsm.change.domain.ChangeResult;
import com.example.backend.itsm.change.domain.ChangeReview;
import com.example.backend.itsm.change.domain.ChangeType;
import com.example.backend.itsm.change.domain.ScheduledChange;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.ChangeRisk;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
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
class ChangeRecordController {

    record PlanBody(
            @NotNull ChangeRisk risk,
            @NotNull Instant start,
            @NotNull Instant end) {

        static @Nullable PlanBody of(@Nullable ChangePlan plan) {
            return plan == null ? null : new PlanBody(plan.risk(), plan.start(), plan.end());
        }

        ChangePlan toPlan() {
            return new ChangePlan(risk, start, end);
        }
    }

    record ChangeRecordBody(
            @NotNull ChangeType type,
            @Valid @Nullable PlanBody plan,
            @NotNull String rollbackPlan) {

        ChangeRecord toRecord() {
            return new ChangeRecord(type, plan == null ? null : plan.toPlan(), rollbackPlan, null);
        }
    }

    record ChangeReviewBody(
            @NotNull ChangeResult result, @NotNull String notes) {

        static @Nullable ChangeReviewBody of(@Nullable ChangeReview review) {
            return review == null ? null : new ChangeReviewBody(review.result(), review.notes());
        }

        ChangeReview toReview() {
            return new ChangeReview(result, notes);
        }
    }

    record ChangeRecordResponse(
            ChangeType type,
            @Nullable PlanBody plan,
            String rollbackPlan,
            @Nullable ChangeReviewBody review) {

        static ChangeRecordResponse of(ChangeRecord record) {
            return new ChangeRecordResponse(
                    record.type(),
                    PlanBody.of(record.plan()),
                    record.rollbackPlan(),
                    ChangeReviewBody.of(record.review()));
        }
    }

    record Status(String name, StatusCategory category) {}

    record ScheduledChangeResponse(String key, String summary, Status status, PlanBody plan, List<String> overlaps) {

        static ScheduledChangeResponse of(ScheduledChange change) {
            ServiceRequest request = change.request();
            return new ScheduledChangeResponse(
                    request.key().value(),
                    request.content().summary(),
                    new Status(request.status().name(), request.status().category()),
                    new PlanBody(
                            change.plan().risk(),
                            change.plan().start(),
                            change.plan().end()),
                    change.overlaps().stream().map(RequestKey::value).toList());
        }
    }

    private final ChangeDesk desk;

    ChangeRecordController(ChangeDesk desk) {
        this.desk = desk;
    }

    @GetMapping("/api/requests/{key}/change-record")
    ChangeRecordResponse recordOf(@PathVariable String key) {
        return ChangeRecordResponse.of(desk.recordOf(RequestKey.parse(key)));
    }

    @PutMapping("/api/requests/{key}/change-record")
    ChangeRecordResponse record(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody ChangeRecordBody body) {
        return ChangeRecordResponse.of(desk.record(RequestKey.parse(key), body.toRecord(), signedIn.user()));
    }

    @PutMapping("/api/requests/{key}/change-record/review")
    ChangeRecordResponse review(@PathVariable String key, @Valid @RequestBody ChangeReviewBody body) {
        return ChangeRecordResponse.of(desk.review(RequestKey.parse(key), body.toReview()));
    }

    @GetMapping("/api/changes")
    List<ScheduledChangeResponse> schedule(
            @AuthenticationPrincipal SignedInUser signedIn, @RequestParam Instant from, @RequestParam Instant to) {
        return desk.schedule(signedIn.user(), from, to).stream()
                .map(ScheduledChangeResponse::of)
                .toList();
    }
}
