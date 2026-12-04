package com.example.backend.itsm.majorincident.domain;

import com.example.backend.servicedesk.request.domain.ServiceRequest;

public record DeclaredIncident(MajorIncident incident, ServiceRequest request) {}
