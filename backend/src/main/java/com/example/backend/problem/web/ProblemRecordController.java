package com.example.backend.problem.web;

import com.example.backend.problem.application.ProblemDesk;
import com.example.backend.problem.domain.ProblemRecord;
import com.example.backend.request.domain.RequestKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ProblemRecordController {

    record ProblemRecordBody(
            @NotNull String rootCause,
            @NotNull String workaround,
            @NotNull Boolean knownError) {

        static ProblemRecordBody of(ProblemRecord record) {
            return new ProblemRecordBody(record.rootCause(), record.workaround(), record.knownError());
        }

        ProblemRecord toRecord() {
            return new ProblemRecord(rootCause, workaround, knownError);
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
}
