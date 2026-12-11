package com.example.backend.servicedesk.requestimport.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItServiceKey;

public record PastRequestsImported(User actor, ItServiceKey itService, int count) {}
