package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.supportdesk.domain.RequestType;
import com.example.backend.platform.supportdesk.domain.RequestTypeDraft;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import java.util.List;
import java.util.Optional;

public interface RequestTypes {

    List<RequestType> findBySupportDesk(SupportDeskId supportDesk);

    Optional<RequestType> find(SupportDeskId supportDesk, RequestTypeId id);

    boolean isStandardChange(RequestTypeId id);

    RequestTypeId insert(SupportDeskId supportDesk, RequestTypeDraft draft);

    void update(RequestTypeId id, RequestTypeDraft draft);

    void delete(RequestTypeId id);
}
