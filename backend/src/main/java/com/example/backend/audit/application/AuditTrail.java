package com.example.backend.audit.application;

import com.example.backend.audit.domain.AuditAction;
import com.example.backend.identity.domain.AccountChanged;
import com.example.backend.identity.domain.InvitationIssued;
import com.example.backend.identity.domain.SignUpPolicyChanged;
import com.example.backend.identity.domain.User;
import com.example.backend.project.domain.ProjectCreated;
import com.example.backend.project.domain.ProjectSettingChanged;
import com.example.backend.shared.domain.SettingChange;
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
                accountName(invited),
                List.of(new SettingChange("role", "", invited.role().name())));
    }

    @EventListener
    void accountChanged(AccountChanged change) {
        log.record(change.actor(), AuditAction.ACCOUNT_CHANGED, accountName(change.account()), change.changes());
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
                },
                requestType == null ? project : project + " / " + requestType,
                change.changes());
    }

    private static String accountName(User user) {
        return user.displayName() + " <" + user.email().value() + ">";
    }
}
