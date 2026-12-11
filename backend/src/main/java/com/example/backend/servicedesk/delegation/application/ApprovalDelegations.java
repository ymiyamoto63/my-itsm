package com.example.backend.servicedesk.delegation.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.delegation.domain.ApprovalDelegation;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ApprovalDelegations {

    Optional<ApprovalDelegation> findBy(UserId delegator);

    List<ApprovalDelegation> findByDelegators(Collection<UserId> delegators);

    void save(UserId delegator, UserId delegate);

    @CanIgnoreReturnValue
    int clear(UserId delegator);
}
