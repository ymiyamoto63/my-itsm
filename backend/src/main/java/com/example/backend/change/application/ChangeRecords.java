package com.example.backend.change.application;

import com.example.backend.change.domain.ChangeRecord;
import com.example.backend.change.domain.ChangeReview;
import com.example.backend.request.domain.RequestId;
import java.util.Optional;

public interface ChangeRecords {

    Optional<ChangeRecord> find(RequestId change);

    void save(RequestId change, ChangeRecord record);

    void saveReview(RequestId change, ChangeReview review);
}
