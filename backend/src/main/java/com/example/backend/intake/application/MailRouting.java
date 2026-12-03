package com.example.backend.intake.application;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.intake.domain.InboundMail;
import com.example.backend.intake.domain.MailOutcome;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.shared.application.MailGatewayOnly;
import com.example.backend.tenant.application.CurrentServiceAccounts;
import com.example.backend.tenant.application.CurrentTenant;
import com.example.backend.tenant.application.TenantMail;
import com.example.backend.tenant.domain.TenantId;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
@MailGatewayOnly
public class MailRouting {

    private final TenantMail tenantMail;
    private final MailIntake intake;
    private final ServiceAccountSelection serviceAccounts;

    public MailRouting(TenantMail tenantMail, MailIntake intake, ServiceAccountSelection serviceAccounts) {
        this.tenantMail = tenantMail;
        this.intake = intake;
        this.serviceAccounts = serviceAccounts;
    }

    public MailOutcome receive(InboundMail mail) {
        if (CurrentTenant.get().isPresent()) {
            return intake.receive(mail);
        }
        Optional<TenantId> tenant = tenantMail.tenantReceiving(
                mail.recipients().stream().map(EmailAddress::value).toList());
        if (tenant.isEmpty()) {
            return MailOutcome.ignored(MailOutcome.Kind.NO_PROJECT);
        }
        try (var _ = CurrentTenant.enter(tenant.get());
                var _ = CurrentServiceAccounts.enter(serviceAccounts.forRequestsWithoutAUser())) {
            return intake.receive(mail);
        }
    }
}
