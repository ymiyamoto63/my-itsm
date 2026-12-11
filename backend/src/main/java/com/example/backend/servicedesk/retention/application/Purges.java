package com.example.backend.servicedesk.retention.application;

import com.example.backend.servicedesk.request.domain.RequestKey;
import java.time.Instant;
import java.util.List;

public interface Purges {

    int countRequests(Instant doneBefore);

    int countAttachments(Instant uploadedBefore, Instant requestsDoneBefore);

    List<RequestKey> deleteRequests(Instant doneBefore);

    int deleteAttachments(Instant uploadedBefore);
}
