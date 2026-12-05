package com.example.backend.configuration.contract.domain;

import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;

public record ContractOption(ServiceOptionId id, String name, String description, boolean added) {}
