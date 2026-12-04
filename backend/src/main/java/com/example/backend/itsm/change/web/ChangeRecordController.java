package com.example.backend.itsm.change.web;

import com.example.backend.itsm.change.application.ChangeDesk;
import com.example.backend.itsm.change.domain.ChangeRecord;
import com.example.backend.itsm.change.domain.ChangeResult;
import com.example.backend.itsm.change.domain.ChangeReview;
import com.example.backend.itsm.change.domain.ChangeType;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ChangeRecordController {

    record ChangeRecordBody(
            @NotNull ChangeType type, @NotNull String rollbackPlan) {

        ChangeRecord toRecord() {
            return new ChangeRecord(type, rollbackPlan, null);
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
            ChangeType type, String rollbackPlan, @Nullable ChangeReviewBody review) {

        static ChangeRecordResponse of(ChangeRecord record) {
            return new ChangeRecordResponse(record.type(), record.rollbackPlan(), ChangeReviewBody.of(record.review()));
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
    ChangeRecordResponse record(@PathVariable String key, @Valid @RequestBody ChangeRecordBody body) {
        return ChangeRecordResponse.of(desk.record(RequestKey.parse(key), body.toRecord()));
    }

    @PutMapping("/api/requests/{key}/change-record/review")
    ChangeRecordResponse review(@PathVariable String key, @Valid @RequestBody ChangeReviewBody body) {
        return ChangeRecordResponse.of(desk.review(RequestKey.parse(key), body.toReview()));
    }
}
