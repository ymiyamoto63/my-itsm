package com.example.backend.operator.domain;

public record TenantUsage(long administrators, long agents, long customers, long requests, long recentRequests) {}
