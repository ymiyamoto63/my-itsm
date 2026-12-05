package com.example.backend.configuration.servicecatalog.application;

import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceOption;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionDraft;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import java.util.List;
import java.util.Optional;

public interface ServiceOptions {

    List<ServiceOption> findByService(ItServiceId service);

    Optional<ServiceOption> find(ServiceOptionId id);

    void insert(ItServiceId service, ServiceOptionDraft draft);

    void update(ServiceOptionId id, ServiceOptionDraft draft);

    void delete(ServiceOptionId id);
}
