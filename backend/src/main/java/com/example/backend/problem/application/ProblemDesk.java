package com.example.backend.problem.application;

import com.example.backend.problem.domain.ProblemRecord;
import com.example.backend.project.domain.WorkCategory;
import com.example.backend.request.application.RequestChanges;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ProblemDesk {

    private final RequestChanges changes;
    private final ProblemRecords records;

    public ProblemDesk(RequestChanges changes, ProblemRecords records) {
        this.changes = changes;
        this.records = records;
    }

    @Transactional(readOnly = true)
    public ProblemRecord recordOf(RequestKey key) {
        return records.find(problem(key).id()).orElse(ProblemRecord.BLANK);
    }

    @Transactional
    public ProblemRecord record(RequestKey key, ProblemRecord record) {
        records.save(problem(key).id(), record);
        return record;
    }

    private ServiceRequest problem(RequestKey key) {
        ServiceRequest request = changes.get(key);
        if (request.workCategory() != WorkCategory.PROBLEM) {
            throw new NotFoundException(key.value() + " is not a problem");
        }
        return request;
    }
}
