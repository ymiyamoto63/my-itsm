package com.example.backend.audit.domain;

import java.util.Arrays;
import java.util.List;

public enum AuditAction {
    USER_INVITED(AuditArea.USERS),
    ACCOUNT_CHANGED(AuditArea.USERS),
    SIGN_UP_CHANGED(AuditArea.USERS),
    PROJECT_CREATED(AuditArea.PROJECTS),
    PROJECT_DETAILS_CHANGED(AuditArea.PROJECTS),
    PORTAL_CHANGED(AuditArea.PROJECTS),
    CALENDAR_CHANGED(AuditArea.PROJECTS),
    REQUEST_TYPE_CREATED(AuditArea.PROJECTS),
    REQUEST_TYPE_CHANGED(AuditArea.PROJECTS),
    REQUEST_TYPE_DELETED(AuditArea.PROJECTS),
    EMAIL_CHANNEL_CHANGED(AuditArea.PROJECTS),
    EMAIL_CHANNEL_DELETED(AuditArea.PROJECTS);

    private final AuditArea area;

    AuditAction(AuditArea area) {
        this.area = area;
    }

    public static List<AuditAction> in(AuditArea area) {
        return Arrays.stream(values()).filter(action -> action.area == area).toList();
    }
}
