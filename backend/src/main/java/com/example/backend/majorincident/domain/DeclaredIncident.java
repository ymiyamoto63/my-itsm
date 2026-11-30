package com.example.backend.majorincident.domain;

import com.example.backend.request.domain.ServiceRequest;

public record DeclaredIncident(MajorIncident incident, ServiceRequest request) {}
