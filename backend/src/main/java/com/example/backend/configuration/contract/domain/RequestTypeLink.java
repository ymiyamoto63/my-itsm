package com.example.backend.configuration.contract.domain;

import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import org.jspecify.annotations.Nullable;

public record RequestTypeLink(ItServiceId service, @Nullable ServiceOptionId option) {}
