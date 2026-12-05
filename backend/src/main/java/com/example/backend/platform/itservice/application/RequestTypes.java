package com.example.backend.platform.itservice.application;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeDraft;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import java.util.List;
import java.util.Optional;

public interface RequestTypes {

    List<RequestType> findByItService(ItServiceId itService);

    Optional<RequestType> find(ItServiceId itService, RequestTypeId id);

    boolean isStandardChange(RequestTypeId id);

    RequestTypeId insert(ItServiceId itService, RequestTypeDraft draft);

    void update(RequestTypeId id, RequestTypeDraft draft);

    void delete(RequestTypeId id);
}
