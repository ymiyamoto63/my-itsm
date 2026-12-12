package com.example.backend.servicedesk.servicefile.domain;

import com.example.backend.platform.itservice.domain.ItServiceKey;

public record FoundServiceFile(ServiceFile file, ItServiceKey service, String serviceName, String text) {}
