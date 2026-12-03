package com.example.backend.operator.application;

import com.example.backend.identity.application.TenantUsers;
import com.example.backend.identity.application.UserAdministration;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Role;
import com.example.backend.operator.domain.TenantUsage;
import com.example.backend.report.application.RequestVolume;
import com.example.backend.request.application.ServiceRequests;
import com.example.backend.shared.application.OperatorOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.Text;
import com.example.backend.tenant.application.TenantJobs;
import com.example.backend.tenant.application.Tenants;
import com.example.backend.tenant.domain.Tenant;
import com.example.backend.tenant.domain.TenantId;
import com.example.backend.tenant.domain.TenantName;
import com.example.backend.tenant.domain.TenantSlug;
import com.example.backend.tenant.domain.TenantStatus;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
@OperatorOnly
public class TenantConsole {

    public record TenantSummary(Tenant tenant, TenantUsage usage) {}

    public record FirstAdministrator(String email, String displayName) {}

    private final Tenants tenants;
    private final TenantJobs jobs;
    private final TenantUsers users;
    private final RequestVolume requests;

    public TenantConsole(Tenants tenants, TenantJobs jobs, TenantUsers users, RequestVolume requests) {
        this.tenants = tenants;
        this.jobs = jobs;
        this.users = users;
        this.requests = requests;
    }

    public List<TenantSummary> list() {
        return tenants.all().stream()
                .map(tenant -> new TenantSummary(tenant, jobs.within(tenant.id(), this::usage)))
                .toList();
    }

    public TenantSummary create(String slug, String name, FirstAdministrator administrator) {
        TenantSlug parsed = TenantSlug.parse(slug)
                .orElseThrow(() ->
                        new InvalidInputException("a tenant slug is 1 to 32 lowercase letters, digits or hyphens"));
        TenantName tenantName = TenantName.parse(name)
                .orElseThrow(() -> new InvalidInputException("a tenant name is 1 to 100 characters"));
        EmailAddress email = emailOf(administrator);
        var _ = Text.required(administrator.displayName(), "displayName", UserAdministration.DISPLAY_NAME_LIMIT);
        Tenant tenant = tenants.create(parsed, tenantName)
                .orElseThrow(() -> new ConflictException("a tenant " + slug + " already exists"));
        return jobs.within(tenant.id(), () -> {
            var _ = users.inviteAdministrator(email, administrator.displayName());
            return new TenantSummary(tenant, usage());
        });
    }

    public TenantSummary inviteAdministrator(TenantId id, FirstAdministrator administrator) {
        Tenant tenant = find(id);
        EmailAddress email = emailOf(administrator);
        return jobs.within(tenant.id(), () -> {
            var _ = users.inviteAdministrator(email, administrator.displayName());
            return new TenantSummary(tenant, usage());
        });
    }

    public TenantSummary changeStatus(TenantId id, TenantStatus status) {
        if (!tenants.setStatus(id, status)) {
            throw new NotFoundException("no tenant " + id.value());
        }
        Tenant tenant = find(id);
        return new TenantSummary(tenant, jobs.within(id, this::usage));
    }

    public void delete(TenantId id, String confirmation) {
        Tenant tenant = find(id);
        if (tenant.isActive()) {
            throw new ConflictException("suspend the tenant " + tenant.slug().value() + " before deleting it");
        }
        if (!tenant.slug().value().equals(confirmation)) {
            throw new InvalidInputException("type the slug of the tenant to delete it");
        }
        if (!tenants.deleteSuspended(id)) {
            throw new ConflictException("the tenant " + tenant.slug().value() + " is no longer suspended");
        }
    }

    private Tenant find(TenantId id) {
        return tenants.find(id).orElseThrow(() -> new NotFoundException("no tenant " + id.value()));
    }

    private static EmailAddress emailOf(FirstAdministrator administrator) {
        return EmailAddress.parse(administrator.email())
                .orElseThrow(() -> new InvalidInputException("email is not an email address"));
    }

    private TenantUsage usage() {
        Map<Role, Long> people = users.countActiveByRole();
        ServiceRequests.Counts counts = requests.count();
        return new TenantUsage(
                people.getOrDefault(Role.ADMIN, 0L),
                people.getOrDefault(Role.AGENT, 0L),
                people.getOrDefault(Role.CUSTOMER, 0L),
                counts.total(),
                counts.recent());
    }
}
