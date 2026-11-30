package com.example.backend.servicecatalog.application;

import com.example.backend.servicecatalog.domain.ItService;
import com.example.backend.servicecatalog.domain.ItServiceDraft;
import com.example.backend.servicecatalog.domain.ItServiceId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ItServices {

    List<ItService> findAll();

    Optional<ItService> find(ItServiceId id);

    List<ItService> findByIds(Set<ItServiceId> ids);

    int count();

    ItService insert(ItServiceDraft draft);

    ItService update(ItServiceId id, ItServiceDraft draft);

    void delete(ItServiceId id);
}
