package com.example.backend.analytics.report.domain;

import java.time.Instant;

public record Outage(Instant start, Instant end) {}
