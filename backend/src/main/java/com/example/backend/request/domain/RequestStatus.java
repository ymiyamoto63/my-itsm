package com.example.backend.request.domain;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public enum RequestStatus {
    WAITING_FOR_SUPPORT,
    IN_PROGRESS,
    WAITING_FOR_CUSTOMER,
    RESOLVED,
    CLOSED;

    public Set<RequestStatus> next() {
        return switch (this) {
            case WAITING_FOR_SUPPORT -> EnumSet.of(IN_PROGRESS, WAITING_FOR_CUSTOMER, RESOLVED);
            case IN_PROGRESS -> EnumSet.of(WAITING_FOR_SUPPORT, WAITING_FOR_CUSTOMER, RESOLVED);
            case WAITING_FOR_CUSTOMER -> EnumSet.of(IN_PROGRESS, RESOLVED);
            case RESOLVED -> EnumSet.of(CLOSED, WAITING_FOR_SUPPORT);
            case CLOSED -> EnumSet.noneOf(RequestStatus.class);
        };
    }

    public Set<ReporterAction> reporterActions() {
        return switch (this) {
            case WAITING_FOR_SUPPORT, IN_PROGRESS, WAITING_FOR_CUSTOMER ->
                EnumSet.of(ReporterAction.REPLY, ReporterAction.RESOLVE);
            case RESOLVED -> EnumSet.of(ReporterAction.REPLY, ReporterAction.REOPEN);
            case CLOSED -> EnumSet.noneOf(ReporterAction.class);
        };
    }

    public RequestStatus afterReporterReply() {
        return this == WAITING_FOR_CUSTOMER ? WAITING_FOR_SUPPORT : this;
    }

    public boolean isOpen() {
        return this != RESOLVED && this != CLOSED;
    }

    public static List<RequestStatus> open() {
        return Arrays.stream(values()).filter(RequestStatus::isOpen).toList();
    }
}
