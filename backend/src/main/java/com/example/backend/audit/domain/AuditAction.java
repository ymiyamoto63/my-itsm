package com.example.backend.audit.domain;

import java.util.Arrays;
import java.util.List;

public enum AuditAction {
    USER_INVITED(AuditArea.USERS),
    ACCOUNT_CHANGED(AuditArea.USERS),
    SIGN_UP_CHANGED(AuditArea.USERS),
    ORGANIZATION_CREATED(AuditArea.USERS),
    ORGANIZATION_RENAMED(AuditArea.USERS),
    ORGANIZATION_DELETED(AuditArea.USERS),
    ORGANIZATION_MEMBER_ADDED(AuditArea.USERS),
    ORGANIZATION_MEMBER_REMOVED(AuditArea.USERS),
    PROJECT_CREATED(AuditArea.PROJECTS),
    PROJECT_DETAILS_CHANGED(AuditArea.PROJECTS),
    PORTAL_CHANGED(AuditArea.PROJECTS),
    CALENDAR_CHANGED(AuditArea.PROJECTS),
    REQUEST_TYPE_CREATED(AuditArea.PROJECTS),
    REQUEST_TYPE_CHANGED(AuditArea.PROJECTS),
    REQUEST_TYPE_DELETED(AuditArea.PROJECTS),
    EMAIL_CHANNEL_CHANGED(AuditArea.PROJECTS),
    EMAIL_CHANNEL_DELETED(AuditArea.PROJECTS),
    WEBHOOK_CREATED(AuditArea.PROJECTS),
    WEBHOOK_DELETED(AuditArea.PROJECTS),
    ON_CALL_CHANGED(AuditArea.PROJECTS),
    ON_CALL_DELETED(AuditArea.PROJECTS),
    ALERT_INTEGRATION_CREATED(AuditArea.PROJECTS),
    ALERT_INTEGRATION_DELETED(AuditArea.PROJECTS),
    ESCALATION_CHANGED(AuditArea.PROJECTS),
    TEAM_CREATED(AuditArea.PROJECTS),
    TEAM_CHANGED(AuditArea.PROJECTS),
    TEAM_DELETED(AuditArea.PROJECTS),
    STAFF_FIELDS_CHANGED(AuditArea.PROJECTS),
    WORKFLOW_CHANGED(AuditArea.PROJECTS),
    SLA_GOALS_CHANGED(AuditArea.PROJECTS),
    CUSTOMER_NOTICE_CHANGED(AuditArea.PROJECTS),
    CUSTOMER_NOTICE_RESET(AuditArea.PROJECTS),
    AUTOMATION_RULE_CREATED(AuditArea.PROJECTS),
    AUTOMATION_RULE_CHANGED(AuditArea.PROJECTS),
    AUTOMATION_RULE_DELETED(AuditArea.PROJECTS),
    ASSET_TYPE_CREATED(AuditArea.ASSETS),
    ASSET_TYPE_CHANGED(AuditArea.ASSETS),
    ASSET_TYPE_DELETED(AuditArea.ASSETS);

    private final AuditArea area;

    AuditAction(AuditArea area) {
        this.area = area;
    }

    public static List<AuditAction> in(AuditArea area) {
        return Arrays.stream(values()).filter(action -> action.area == area).toList();
    }
}
