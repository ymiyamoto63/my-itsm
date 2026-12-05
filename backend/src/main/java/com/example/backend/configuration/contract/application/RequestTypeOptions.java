package com.example.backend.configuration.contract.application;

import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface RequestTypeOptions {

    Optional<ServiceOptionId> optionOf(RequestTypeId type);

    void assign(RequestTypeId type, @Nullable ServiceOptionId option);
}
