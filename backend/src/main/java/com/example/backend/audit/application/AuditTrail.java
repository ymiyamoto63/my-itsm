package com.example.backend.audit.application;

import com.example.backend.announcement.domain.AnnouncementChanged;
import com.example.backend.asset.domain.AssetTypeChanged;
import com.example.backend.audit.domain.AuditAction;
import com.example.backend.automation.domain.AutomationRuleChanged;
import com.example.backend.branding.domain.BrandingChanged;
import com.example.backend.dataexport.domain.TenantExported;
import com.example.backend.identity.domain.AccountChanged;
import com.example.backend.identity.domain.InvitationIssued;
import com.example.backend.identity.domain.SignUpPolicyChanged;
import com.example.backend.identity.domain.User;
import com.example.backend.notification.domain.CustomerNoticeChanged;
import com.example.backend.organization.domain.OrganizationChanged;
import com.example.backend.project.domain.ProjectCreated;
import com.example.backend.project.domain.ProjectSettingChanged;
import com.example.backend.serviceaccount.domain.ServiceAccountChanged;
import com.example.backend.servicecatalog.domain.ItServiceChanged;
import com.example.backend.shared.domain.SettingChange;
import com.example.backend.workflow.domain.ProjectProcessChanged;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class AuditTrail {

    private final AuditLog log;

    AuditTrail(AuditLog log) {
        this.log = log;
    }

    @EventListener
    void invited(InvitationIssued invitation) {
        User invited = invitation.invited();
        log.record(
                invitation.inviter(),
                AuditAction.USER_INVITED,
                invited.nameWithEmail(),
                List.of(new SettingChange("role", "", invited.role().name())));
    }

    @EventListener
    void accountChanged(AccountChanged change) {
        log.record(change.actor(), AuditAction.ACCOUNT_CHANGED, change.account().nameWithEmail(), change.changes());
    }

    @EventListener
    void signUpChanged(SignUpPolicyChanged change) {
        log.record(
                change.actor(),
                AuditAction.SIGN_UP_CHANGED,
                "",
                List.of(new SettingChange(
                        "customerSignUp", String.valueOf(!change.open()), String.valueOf(change.open()))));
    }

    @EventListener
    void brandingChanged(BrandingChanged change) {
        log.record(
                change.actor(),
                switch (change.kind()) {
                    case RENAMED -> AuditAction.TENANT_RENAMED;
                    case LOGO_CHANGED -> AuditAction.TENANT_LOGO_CHANGED;
                    case LOGO_REMOVED -> AuditAction.TENANT_LOGO_REMOVED;
                },
                "",
                change.changes());
    }

    @EventListener
    void exported(TenantExported export) {
        log.record(export.actor(), AuditAction.TENANT_EXPORTED, "", List.of());
    }

    @EventListener
    void projectCreated(ProjectCreated created) {
        log.record(
                created.creator(),
                AuditAction.PROJECT_CREATED,
                created.project().key().value(),
                List.of(new SettingChange(
                        "name", "", created.project().details().name())));
    }

    @EventListener
    void projectChanged(ProjectSettingChanged change) {
        String project = change.project().value();
        String requestType = change.requestType();
        log.record(
                change.actor(),
                switch (change.setting()) {
                    case DETAILS -> AuditAction.PROJECT_DETAILS_CHANGED;
                    case PORTAL -> AuditAction.PORTAL_CHANGED;
                    case CALENDAR -> AuditAction.CALENDAR_CHANGED;
                    case REQUEST_TYPE_CREATED -> AuditAction.REQUEST_TYPE_CREATED;
                    case REQUEST_TYPE_CHANGED -> AuditAction.REQUEST_TYPE_CHANGED;
                    case REQUEST_TYPE_DELETED -> AuditAction.REQUEST_TYPE_DELETED;
                    case EMAIL_CHANNEL_CHANGED -> AuditAction.EMAIL_CHANNEL_CHANGED;
                    case EMAIL_CHANNEL_DELETED -> AuditAction.EMAIL_CHANNEL_DELETED;
                    case WEBHOOK_CREATED -> AuditAction.WEBHOOK_CREATED;
                    case WEBHOOK_DELETED -> AuditAction.WEBHOOK_DELETED;
                    case ON_CALL -> AuditAction.ON_CALL_CHANGED;
                    case ON_CALL_DELETED -> AuditAction.ON_CALL_DELETED;
                    case ALERT_INTEGRATION_CREATED -> AuditAction.ALERT_INTEGRATION_CREATED;
                    case ALERT_INTEGRATION_DELETED -> AuditAction.ALERT_INTEGRATION_DELETED;
                    case ESCALATION -> AuditAction.ESCALATION_CHANGED;
                    case TEAM_CREATED -> AuditAction.TEAM_CREATED;
                    case TEAM_CHANGED -> AuditAction.TEAM_CHANGED;
                    case TEAM_DELETED -> AuditAction.TEAM_DELETED;
                    case STAFF_FIELDS_CHANGED -> AuditAction.STAFF_FIELDS_CHANGED;
                    case SLA_METRICS_CHANGED -> AuditAction.SLA_METRICS_CHANGED;
                    case PORTAL_ACCESS -> AuditAction.PORTAL_ACCESS_CHANGED;
                    case AGENTS -> AuditAction.PROJECT_AGENTS_CHANGED;
                },
                requestType == null ? project : project + " / " + requestType,
                change.changes());
    }

    @EventListener
    void organizationChanged(OrganizationChanged change) {
        log.record(
                change.actor(),
                switch (change.kind()) {
                    case CREATED -> AuditAction.ORGANIZATION_CREATED;
                    case RENAMED -> AuditAction.ORGANIZATION_RENAMED;
                    case DELETED -> AuditAction.ORGANIZATION_DELETED;
                    case MEMBER_ADDED -> AuditAction.ORGANIZATION_MEMBER_ADDED;
                    case MEMBER_REMOVED -> AuditAction.ORGANIZATION_MEMBER_REMOVED;
                },
                change.organization(),
                change.changes());
    }

    @EventListener
    void serviceAccountChanged(ServiceAccountChanged change) {
        log.record(
                change.actor(),
                switch (change.kind()) {
                    case CREATED -> AuditAction.SERVICE_ACCOUNT_CREATED;
                    case CHANGED -> AuditAction.SERVICE_ACCOUNT_CHANGED;
                    case DELETED -> AuditAction.SERVICE_ACCOUNT_DELETED;
                    case MEMBER_ADDED -> AuditAction.SERVICE_ACCOUNT_MEMBER_ADDED;
                    case MEMBER_REMOVED -> AuditAction.SERVICE_ACCOUNT_MEMBER_REMOVED;
                    case SITES_CHANGED -> AuditAction.SITES_CHANGED;
                    case DEPARTMENTS_CHANGED -> AuditAction.DEPARTMENTS_CHANGED;
                },
                change.subject(),
                change.changes());
    }

    @EventListener
    void processChanged(ProjectProcessChanged change) {
        log.record(
                change.actor(),
                switch (change.part()) {
                    case WORKFLOW -> AuditAction.WORKFLOW_CHANGED;
                    case SLA_GOALS -> AuditAction.SLA_GOALS_CHANGED;
                },
                change.requestType() == null
                        ? change.project().value()
                        : change.project().value() + " / " + change.requestType(),
                change.changes());
    }

    @EventListener
    void noticeChanged(CustomerNoticeChanged change) {
        List<SettingChange> changes = new ArrayList<>();
        changes.add(new SettingChange("notice", "", change.event().name()));
        changes.addAll(change.changes());
        log.record(
                change.actor(),
                change.reset() ? AuditAction.CUSTOMER_NOTICE_RESET : AuditAction.CUSTOMER_NOTICE_CHANGED,
                change.project().value(),
                changes);
    }

    @EventListener
    void ruleChanged(AutomationRuleChanged change) {
        log.record(
                change.actor(),
                switch (change.kind()) {
                    case CREATED -> AuditAction.AUTOMATION_RULE_CREATED;
                    case CHANGED -> AuditAction.AUTOMATION_RULE_CHANGED;
                    case DELETED -> AuditAction.AUTOMATION_RULE_DELETED;
                },
                change.project().value() + " / " + change.rule(),
                change.changes());
    }

    @EventListener
    void assetTypeChanged(AssetTypeChanged change) {
        log.record(
                change.actor(),
                switch (change.kind()) {
                    case CREATED -> AuditAction.ASSET_TYPE_CREATED;
                    case CHANGED -> AuditAction.ASSET_TYPE_CHANGED;
                    case DELETED -> AuditAction.ASSET_TYPE_DELETED;
                },
                change.type(),
                change.changes());
    }

    @EventListener
    void announcementChanged(AnnouncementChanged change) {
        log.record(
                change.actor(),
                switch (change.kind()) {
                    case CREATED -> AuditAction.ANNOUNCEMENT_CREATED;
                    case CHANGED -> AuditAction.ANNOUNCEMENT_CHANGED;
                    case DELETED -> AuditAction.ANNOUNCEMENT_DELETED;
                },
                change.title(),
                change.changes());
    }

    @EventListener
    void serviceChanged(ItServiceChanged change) {
        log.record(
                change.actor(),
                switch (change.kind()) {
                    case CREATED -> AuditAction.SERVICE_CREATED;
                    case CHANGED -> AuditAction.SERVICE_CHANGED;
                    case DELETED -> AuditAction.SERVICE_DELETED;
                },
                change.service(),
                change.changes());
    }
}
