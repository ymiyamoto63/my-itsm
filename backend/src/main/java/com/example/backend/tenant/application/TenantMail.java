package com.example.backend.tenant.application;

import com.example.backend.tenant.domain.Tenant;
import com.example.backend.tenant.domain.TenantId;
import com.example.backend.tenant.domain.TenantSlug;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TenantMail {

    private final Tenants tenants;
    private final String domain;

    TenantMail(Tenants tenants, @Value("${app.inbound-mail.domain:}") String domain) {
        this.tenants = tenants;
        this.domain = domain.toLowerCase(Locale.ROOT);
    }

    public Optional<String> addressDomain() {
        if (domain.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(
                tenants.find(CurrentTenant.require()).orElseThrow().slug().value() + "." + domain);
    }

    public Optional<TenantId> tenantReceiving(Collection<String> recipients) {
        if (domain.isEmpty()) {
            return Optional.empty();
        }
        String suffix = "." + domain;
        return recipients.stream()
                .map(recipient ->
                        recipient.substring(recipient.lastIndexOf('@') + 1).toLowerCase(Locale.ROOT))
                .filter(host -> host.endsWith(suffix))
                .map(host -> host.substring(0, host.length() - suffix.length()))
                .flatMap(slug -> TenantSlug.parse(slug).flatMap(tenants::findActiveBySlug).stream())
                .map(Tenant::id)
                .findFirst();
    }
}
