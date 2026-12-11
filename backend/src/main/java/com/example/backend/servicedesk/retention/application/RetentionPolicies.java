package com.example.backend.servicedesk.retention.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.retention.domain.RetentionPolicy;
import java.util.Optional;

public interface RetentionPolicies {

    Optional<AppliedPolicy> find();

    void save(RetentionPolicy policy, UserId setBy);

    void clear();
}
