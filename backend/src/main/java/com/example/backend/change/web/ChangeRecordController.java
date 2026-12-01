package com.example.backend.change.web;

import com.example.backend.change.application.ChangeDesk;
import com.example.backend.change.domain.ChangeRecord;
import com.example.backend.change.domain.ChangeType;
import com.example.backend.request.domain.RequestKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ChangeRecordController {

    record ChangeRecordBody(
            @NotNull ChangeType type, @NotNull String rollbackPlan) {

        static ChangeRecordBody of(ChangeRecord record) {
            return new ChangeRecordBody(record.type(), record.rollbackPlan());
        }

        ChangeRecord toRecord() {
            return new ChangeRecord(type, rollbackPlan);
        }
    }

    private final ChangeDesk desk;

    ChangeRecordController(ChangeDesk desk) {
        this.desk = desk;
    }

    @GetMapping("/api/requests/{key}/change-record")
    ChangeRecordBody recordOf(@PathVariable String key) {
        return ChangeRecordBody.of(desk.recordOf(RequestKey.parse(key)));
    }

    @PutMapping("/api/requests/{key}/change-record")
    ChangeRecordBody record(@PathVariable String key, @Valid @RequestBody ChangeRecordBody body) {
        return ChangeRecordBody.of(desk.record(RequestKey.parse(key), body.toRecord()));
    }
}
