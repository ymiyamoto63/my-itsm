package com.example.backend.configuration.contract.application;

import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.platform.project.domain.RequestTypeId;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface RequestTypeServices {

    Optional<ItServiceId> serviceOf(RequestTypeId type);

    void assign(RequestTypeId type, @Nullable ItServiceId service);
}
