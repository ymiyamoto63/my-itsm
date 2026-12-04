package com.example.backend.configuration.servicecatalog.application;

import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ItServiceDraft;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ItServices {

    List<ItService> findAll();

    Optional<ItService> find(ItServiceId id);

    List<ItService> findByIds(Set<ItServiceId> ids);

    int count();

    ItServiceId insert(ItServiceDraft draft);

    void update(ItServiceId id, ItServiceDraft draft);

    void delete(ItServiceId id);
}
