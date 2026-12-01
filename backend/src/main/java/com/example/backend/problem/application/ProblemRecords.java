package com.example.backend.problem.application;

import com.example.backend.problem.domain.ProblemRecord;
import com.example.backend.request.domain.RequestId;
import java.util.Optional;

public interface ProblemRecords {

    Optional<ProblemRecord> find(RequestId problem);

    void save(RequestId problem, ProblemRecord record);
}
