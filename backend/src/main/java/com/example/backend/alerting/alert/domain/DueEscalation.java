package com.example.backend.alerting.alert.domain;

import com.example.backend.platform.itservice.domain.ItServiceKey;

public record DueEscalation(AlertId alert, ItServiceKey itService, int position, EscalationStep step) {}
