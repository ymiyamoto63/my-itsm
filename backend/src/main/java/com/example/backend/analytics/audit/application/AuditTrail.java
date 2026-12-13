package com.example.backend.analytics.audit.application;

import com.example.backend.analytics.audit.domain.AuditAction;
import com.example.backend.analytics.monthlyreport.domain.MonthlyReportChanged;
import com.example.backend.configuration.asset.domain.AssetTypeChanged;
import com.example.backend.configuration.contract.domain.ContractChanged;
import com.example.backend.configuration.servicecatalog.domain.CatalogEntryChanged;
import com.example.backend.integration.assistant.domain.AssistantSettingChanged;
import com.example.backend.integration.automation.domain.AutomationRuleChanged;
import com.example.backend.integration.notification.domain.CustomerNoticeChanged;
import com.example.backend.itsm.change.domain.ChangeFreeze;
import com.example.backend.itsm.change.domain.ChangeFreezeChanged;
import com.example.backend.itsm.maintenancewindow.domain.MaintenanceWindowsChanged;
import com.example.backend.platform.branding.domain.BrandingChanged;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.department.domain.DepartmentChanged;
import com.example.backend.platform.identity.domain.AccountChanged;
import com.example.backend.platform.identity.domain.CredentialChanged;
import com.example.backend.platform.identity.domain.InvitationIssued;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItServiceCreated;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
import com.example.backend.platform.organization.domain.CustomerCompanyChanged;
import com.example.backend.platform.organization.domain.OrganizationChanged;
import com.example.backend.platform.workflow.domain.ItServiceProcessChanged;
import com.example.backend.selfservice.announcement.domain.AnnouncementChanged;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWorkChanged;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.requestimport.domain.PastRequestsImported;
import com.example.backend.servicedesk.retention.domain.DataPurged;
import com.example.backend.servicedesk.retention.domain.LegalHoldChanged;
import com.example.backend.servicedesk.retention.domain.RetentionChanged;
import com.example.backend.servicedesk.retention.domain.RetentionPolicy;
import com.example.backend.servicedesk.vendor.domain.Vendor;
import com.example.backend.servicedesk.vendor.domain.VendorChanged;
import com.example.backend.shared.domain.SettingChange;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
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
    void credentialChanged(CredentialChanged change) {
        log.record(
                change.user(),
                switch (change.change()) {
                    case API_TOKEN_ISSUED -> AuditAction.API_TOKEN_ISSUED;
                    case API_TOKEN_REVOKED -> AuditAction.API_TOKEN_REVOKED;
                    case APP_AUTHORIZED -> AuditAction.APP_AUTHORIZED;
                    case PASSWORD_CHANGED -> AuditAction.PASSWORD_CHANGED;
                },
                change.user().nameWithEmail(),
                change.details());
    }

    @EventListener
    void assistantChanged(AssistantSettingChanged change) {
        log.record(
                change.actor(),
                AuditAction.ASSISTANT_CHANGED,
                "",
                List.of(new SettingChange(
                        "assistantEnabled", String.valueOf(!change.enabled()), String.valueOf(change.enabled()))));
    }

    @EventListener
    void brandingChanged(BrandingChanged change) {
        log.record(
                change.actor(),
                switch (change.kind()) {
                    case RENAMED -> AuditAction.SERVICE_DESK_RENAMED;
                    case RECOLORED -> AuditAction.BRAND_COLOR_CHANGED;
                    case LOGO_CHANGED -> AuditAction.LOGO_CHANGED;
                    case LOGO_REMOVED -> AuditAction.LOGO_REMOVED;
                },
                "",
                change.changes());
    }

    @EventListener
    void itServiceCreated(ItServiceCreated created) {
        log.record(
                created.creator(),
                AuditAction.SERVICE_CREATED,
                created.itService().key().value(),
                List.of(new SettingChange(
                        "name", "", created.itService().details().name())));
    }

    @EventListener
    void pastRequestsImported(PastRequestsImported imported) {
        log.record(
                imported.actor(),
                AuditAction.PAST_REQUESTS_IMPORTED,
                imported.itService().value(),
                List.of(new SettingChange("requests", "", String.valueOf(imported.count()))));
    }

    @EventListener
    void retentionChanged(RetentionChanged change) {
        RetentionPolicy before = change.before();
        RetentionPolicy after = change.after();
        log.record(
                change.actor(),
                AuditAction.RETENTION_CHANGED,
                "",
                List.of(
                        new SettingChange(
                                "requestYears",
                                before == null ? "" : String.valueOf(before.requestYears()),
                                after == null ? "" : String.valueOf(after.requestYears())),
                        new SettingChange(
                                "attachmentYears",
                                before == null ? "" : String.valueOf(before.attachmentYears()),
                                after == null ? "" : String.valueOf(after.attachmentYears())),
                        new SettingChange(
                                "serviceFileDays",
                                before == null ? "" : String.valueOf(before.serviceFileDays()),
                                after == null ? "" : String.valueOf(after.serviceFileDays())),
                        new SettingChange(
                                "endedCompanyDays",
                                before == null ? "" : String.valueOf(before.endedCompanyDays()),
                                after == null ? "" : String.valueOf(after.endedCompanyDays()))));
    }

    @EventListener
    void legalHoldChanged(LegalHoldChanged change) {
        log.record(
                change.actor(),
                change.placed() ? AuditAction.LEGAL_HOLD_PLACED : AuditAction.LEGAL_HOLD_LIFTED,
                change.target(),
                List.of());
    }

    @EventListener
    void dataPurged(DataPurged purged) {
        log.record(
                purged.actor(),
                AuditAction.DATA_PURGED,
                "",
                List.of(
                        new SettingChange(
                                "deletedRequestCount",
                                "",
                                String.valueOf(purged.requests().size())),
                        new SettingChange(
                                "deletedRequests",
                                "",
                                purged.requests().stream()
                                        .map(RequestKey::value)
                                        .collect(Collectors.joining(" "))),
                        new SettingChange("deletedAttachments", "", String.valueOf(purged.attachments())),
                        new SettingChange("deletedServiceFiles", "", String.valueOf(purged.serviceFiles())),
                        new SettingChange("endedCompanies", "", String.join("、", purged.endedCompanies())),
                        new SettingChange("deletedAssets", "", String.valueOf(purged.assets())),
                        new SettingChange("anonymizedCustomers", "", String.valueOf(purged.anonymizedCustomers()))));
    }

    @EventListener
    void itServiceChanged(ItServiceSettingChanged change) {
        String itService = change.itService().value();
        String requestType = change.requestType();
        log.record(
                change.actor(),
                switch (change.setting()) {
                    case DETAILS -> AuditAction.SERVICE_DETAILS_CHANGED;
                    case PORTAL -> AuditAction.PORTAL_CHANGED;
                    case REQUEST_TYPE_CREATED -> AuditAction.REQUEST_TYPE_CREATED;
                    case REQUEST_TYPE_CHANGED -> AuditAction.REQUEST_TYPE_CHANGED;
                    case REQUEST_TYPE_DELETED -> AuditAction.REQUEST_TYPE_DELETED;
                    case EMAIL_CHANNEL_CHANGED -> AuditAction.EMAIL_CHANNEL_CHANGED;
                    case EMAIL_CHANNEL_DELETED -> AuditAction.EMAIL_CHANNEL_DELETED;
                    case WEBHOOK_CREATED -> AuditAction.WEBHOOK_CREATED;
                    case WEBHOOK_DELETED -> AuditAction.WEBHOOK_DELETED;
                    case ALERT_INTEGRATION_CREATED -> AuditAction.ALERT_INTEGRATION_CREATED;
                    case ALERT_INTEGRATION_DELETED -> AuditAction.ALERT_INTEGRATION_DELETED;
                    case STAFF_FIELDS_CHANGED -> AuditAction.STAFF_FIELDS_CHANGED;
                    case SLA_METRICS_CHANGED -> AuditAction.SLA_METRICS_CHANGED;
                },
                requestType == null ? itService : itService + " / " + requestType,
                change.changes());
    }

    @EventListener
    void customerCompanyChanged(CustomerCompanyChanged change) {
        log.record(
                change.actor(),
                switch (change.kind()) {
                    case CREATED -> AuditAction.CUSTOMER_COMPANY_CREATED;
                    case RENAMED -> AuditAction.CUSTOMER_COMPANY_RENAMED;
                    case DELETED -> AuditAction.CUSTOMER_COMPANY_DELETED;
                },
                change.company(),
                change.changes());
    }

    @EventListener
    void monthlyReportChanged(MonthlyReportChanged change) {
        log.record(change.actor(), AuditAction.MONTHLY_REPORT_CHANGED, change.company(), change.changes());
    }

    @EventListener
    void departmentChanged(DepartmentChanged change) {
        log.record(
                change.actor(),
                switch (change.kind()) {
                    case CREATED -> AuditAction.DEPARTMENT_CREATED;
                    case CHANGED -> AuditAction.DEPARTMENT_CHANGED;
                    case DELETED -> AuditAction.DEPARTMENT_DELETED;
                    case CALENDAR_CHANGED -> AuditAction.CALENDAR_CHANGED;
                    case TEAM_CREATED -> AuditAction.TEAM_CREATED;
                    case TEAM_CHANGED -> AuditAction.TEAM_CHANGED;
                    case TEAM_DELETED -> AuditAction.TEAM_DELETED;
                    case ON_CALL_CHANGED -> AuditAction.ON_CALL_CHANGED;
                    case ON_CALL_DELETED -> AuditAction.ON_CALL_DELETED;
                    case ESCALATION_CHANGED -> AuditAction.ESCALATION_CHANGED;
                },
                change.department(),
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
                    case MOVED -> AuditAction.ORGANIZATION_MOVED;
                    case MEMBER_ADDED -> AuditAction.ORGANIZATION_MEMBER_ADDED;
                    case MEMBER_REMOVED -> AuditAction.ORGANIZATION_MEMBER_REMOVED;
                },
                change.organization(),
                change.changes());
    }

    @EventListener
    void processChanged(ItServiceProcessChanged change) {
        log.record(
                change.actor(),
                switch (change.part()) {
                    case WORKFLOW -> AuditAction.WORKFLOW_CHANGED;
                    case SLA_GOALS -> AuditAction.SLA_GOALS_CHANGED;
                },
                change.requestType() == null
                        ? change.itService().value()
                        : change.itService().value() + " / " + change.requestType(),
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
                change.itService().value(),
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
                change.itService().value() + " / " + change.rule(),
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
                    case NOTIFIED -> AuditAction.ANNOUNCEMENT_NOTIFIED;
                },
                change.title(),
                change.changes());
    }

    @EventListener
    void maintenanceWindowsChanged(MaintenanceWindowsChanged change) {
        log.record(change.actor(), AuditAction.MAINTENANCE_WINDOWS_CHANGED, change.company(), List.of(change.change()));
    }

    @EventListener
    void vendorChanged(VendorChanged change) {
        Vendor before = change.before();
        Vendor after = change.after();
        AuditAction action = before == null
                ? AuditAction.VENDOR_ADDED
                : after == null ? AuditAction.VENDOR_REMOVED : AuditAction.VENDOR_CHANGED;
        log.record(
                change.actor(),
                action,
                after == null ? Objects.requireNonNull(before).name() : after.name(),
                List.of(new SettingChange(
                        "vendor", before == null ? "" : before.describe(), after == null ? "" : after.describe())));
    }

    @EventListener
    void recurringWorkChanged(RecurringWorkChanged change) {
        AuditAction action = change.before() == null
                ? AuditAction.RECURRING_WORK_ADDED
                : change.after() == null ? AuditAction.RECURRING_WORK_REMOVED : AuditAction.RECURRING_WORK_CHANGED;
        log.record(
                change.actor(),
                action,
                change.itService().value() + " / " + change.summary(),
                List.of(new SettingChange(
                        "recurringWork",
                        Objects.requireNonNullElse(change.before(), ""),
                        Objects.requireNonNullElse(change.after(), ""))));
    }

    @EventListener
    void changeFreezeChanged(ChangeFreezeChanged change) {
        ChangeFreeze freeze = change.freeze();
        DateTimeFormatter shown = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
                .withZone(BusinessCalendar.standard().zone());
        String period = shown.format(freeze.start()) + " 〜 " + shown.format(freeze.end());
        log.record(
                change.actor(),
                change.added() ? AuditAction.CHANGE_FREEZE_ADDED : AuditAction.CHANGE_FREEZE_REMOVED,
                freeze.name(),
                List.of(
                        change.added()
                                ? new SettingChange("changeFreezePeriod", "", period)
                                : new SettingChange("changeFreezePeriod", period, "")));
    }

    @EventListener
    void contractChanged(ContractChanged change) {
        log.record(
                change.actor(),
                switch (change.kind()) {
                    case CREATED -> AuditAction.CONTRACT_CREATED;
                    case CHANGED -> AuditAction.CONTRACT_CHANGED;
                    case DELETED -> AuditAction.CONTRACT_DELETED;
                },
                change.contract(),
                change.changes());
    }

    @EventListener
    void serviceChanged(CatalogEntryChanged change) {
        log.record(change.actor(), AuditAction.SERVICE_CHANGED, change.service(), change.changes());
    }
}
