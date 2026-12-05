package com.example.backend.configuration.servicecatalog.application;

import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceTier;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ItServices {

    List<ItService> findAll();

    Optional<ItService> find(ItServiceId id);

    Optional<ItService> findByKey(SupportDeskKey key);

    List<ItService> findByIds(Set<ItServiceId> ids);

    void changeTier(ItServiceId id, ServiceTier tier);
}
