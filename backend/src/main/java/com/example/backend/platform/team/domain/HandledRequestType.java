package com.example.backend.platform.team.domain;

import com.example.backend.platform.itservice.domain.RequestTypeId;

public record HandledRequestType(RequestTypeId id, String name, String itServiceName) {}
