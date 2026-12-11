package com.example.backend.servicedesk.retention.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.retention.domain.HeldTarget;
import com.example.backend.servicedesk.retention.domain.LegalHold;
import com.example.backend.servicedesk.retention.domain.LegalHoldId;
import java.util.List;
import java.util.Optional;

public interface LegalHolds {

    List<LegalHold> list();

    Optional<HeldTarget> company(CustomerCompanyId company);

    Optional<HeldTarget> request(RequestKey key);

    boolean place(HeldTarget target, UserId placedBy);

    Optional<LegalHold> lift(LegalHoldId id);
}
