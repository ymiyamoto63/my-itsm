package com.example.backend.platform.team.domain;

import com.example.backend.platform.supportdesk.domain.RequestTypeId;

public record HandledRequestType(RequestTypeId id, String name) {}
