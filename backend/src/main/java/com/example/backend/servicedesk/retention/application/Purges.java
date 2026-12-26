package com.example.backend.servicedesk.retention.application;

import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface Purges {

    void waitForHoldsBeingPlaced();

    int countRequests(Instant doneBefore);

    int countAttachments(Instant uploadedBefore, Instant requestsDoneBefore);

    List<RequestKey> deleteRequests(Instant doneBefore);

    int deleteAttachments(Instant uploadedBefore);

    Optional<String> unheldCompanyWithData(CustomerCompanyId company, List<CustomerCompanyId> ended);

    List<RequestKey> deleteRequestsOf(CustomerCompanyId company, List<CustomerCompanyId> ended);

    int anonymizeCustomersOf(CustomerCompanyId company, Instant now);
}
