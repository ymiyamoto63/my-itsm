package com.example.backend.platform.workflow.domain;

import java.util.EnumSet;
import java.util.Set;

public enum StatusCategory {
    WAITING_FOR_SUPPORT,
    IN_PROGRESS,
    WAITING_FOR_CUSTOMER,
    WAITING_FOR_VENDOR,
    RESOLVED,
    CLOSED;

    public Set<ReporterAction> reporterActions() {
        return switch (this) {
            case WAITING_FOR_SUPPORT, IN_PROGRESS, WAITING_FOR_CUSTOMER, WAITING_FOR_VENDOR ->
                EnumSet.of(ReporterAction.REPLY, ReporterAction.RESOLVE);
            case RESOLVED -> EnumSet.of(ReporterAction.REPLY, ReporterAction.REOPEN);
            case CLOSED -> EnumSet.noneOf(ReporterAction.class);
        };
    }

    public boolean isOpen() {
        return this != RESOLVED && this != CLOSED;
    }
}
