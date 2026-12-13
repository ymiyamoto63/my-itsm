package com.example.backend.servicedesk.servicefile.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.servicedesk.request.domain.AttachmentFile;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.servicefile.domain.FileState;
import com.example.backend.servicedesk.servicefile.domain.FoundServiceFile;
import com.example.backend.servicedesk.servicefile.domain.ServiceFile;
import com.example.backend.servicedesk.servicefile.domain.ServiceFileDraft;
import com.example.backend.servicedesk.servicefile.domain.ServiceFileId;
import com.example.backend.shared.domain.SearchTerms;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface ServiceFiles {

    List<ServiceFile> list(ItServiceId itService);

    Optional<ServiceFile> find(ItServiceId itService, ServiceFileId id);

    byte[] content(ServiceFileId id);

    ServiceFile insert(
            ItServiceId itService,
            ServiceFileDraft draft,
            AttachmentFile file,
            UserId uploader,
            String text,
            FileState state,
            @Nullable RequestId approvalRequest);

    List<FoundServiceFile> searchPublished(SearchTerms terms, Instant now, int limit);

    Optional<ServiceFileId> findAwaiting(RequestId approvalRequest);

    void conclude(ServiceFileId id, FileState state);

    void delete(ItServiceId itService, ServiceFileId id);

    int countExpiredBefore(Instant before);

    int deleteExpiredBefore(Instant before);
}
