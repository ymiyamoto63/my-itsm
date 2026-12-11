package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.AttemptKind;
import java.time.OffsetDateTime;

public interface LimitedAttempts {

    void lock(AttemptKind kind, String account, String clientAddress);

    long countByAccount(AttemptKind kind, String account, OffsetDateTime since);

    long countByClientAddress(AttemptKind kind, String clientAddress, OffsetDateTime since);

    void add(AttemptKind kind, String account, String clientAddress, OffsetDateTime at);

    void forget(AttemptKind kind, String account);

    void deleteBefore(OffsetDateTime cutoff);
}
