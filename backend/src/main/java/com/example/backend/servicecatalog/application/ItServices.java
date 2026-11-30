package com.example.backend.servicecatalog.application;

import com.example.backend.servicecatalog.domain.ItService;
import com.example.backend.servicecatalog.domain.ItServiceDraft;
import com.example.backend.servicecatalog.domain.ItServiceId;
import java.util.List;
import java.util.Optional;

public interface ItServices {

    List<ItService> findAll();

    Optional<ItService> find(ItServiceId id);

    int count();

    ItService insert(ItServiceDraft draft);

    ItService update(ItServiceId id, ItServiceDraft draft);

    void delete(ItServiceId id);
}
