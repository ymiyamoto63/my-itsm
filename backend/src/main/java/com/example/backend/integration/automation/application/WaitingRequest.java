package com.example.backend.integration.automation.application;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.time.Instant;

public record WaitingRequest(RequestKey key, ItServiceId itService, Instant since) {}
