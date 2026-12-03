package com.example.backend.tenant.application;

import com.example.backend.tenant.domain.Tenant;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TenantSite {

    private final Tenants tenants;
    private final URI baseUrl;
    private final String domain;

    TenantSite(Tenants tenants, @Value("${app.base-url}") URI baseUrl, @Value("${app.tenant.domain:}") String domain) {
        this.tenants = tenants;
        this.baseUrl = baseUrl;
        this.domain = domain;
    }

    public URI link(String path) {
        Tenant tenant = tenants.find(CurrentTenant.require()).orElseThrow();
        URI root = domain.isEmpty()
                ? baseUrl.resolve("/t/" + tenant.slug().value() + "/")
                : URI.create(baseUrl.getScheme() + "://" + tenant.slug().value() + "." + domain
                        + (baseUrl.getPort() == -1 ? "" : ":" + baseUrl.getPort()) + "/");
        return root.resolve(path);
    }
}
