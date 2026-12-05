package com.example.backend.configuration.contract.domain;

import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ServiceOption;
import org.jspecify.annotations.Nullable;

public record RequestTypeIntake(ItService service, @Nullable ServiceOption option) {

    public String serviceName() {
        return service.draft().name();
    }

    public String optionName() {
        return option == null ? "" : option.draft().name();
    }
}
