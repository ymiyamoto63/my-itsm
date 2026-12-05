package com.example.backend.configuration.servicecatalog.domain;

import com.example.backend.platform.itservice.domain.ItServiceId;

public record ServiceOption(ServiceOptionId id, ItServiceId service, ServiceOptionDraft draft) {}
