package com.example.backend.branding.application;

import com.example.backend.branding.domain.Branding;
import com.example.backend.branding.domain.BrandingChanged;
import com.example.backend.branding.domain.Logo;
import com.example.backend.identity.domain.User;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import com.example.backend.tenant.application.CurrentTenant;
import com.example.backend.tenant.application.Tenants;
import com.example.backend.tenant.domain.TenantName;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class TenantBranding {

    private final Tenants tenants;
    private final Logos logos;
    private final ApplicationEventPublisher events;

    public TenantBranding(Tenants tenants, Logos logos, ApplicationEventPublisher events) {
        this.tenants = tenants;
        this.logos = logos;
        this.events = events;
    }

    @Anyone
    @Transactional(readOnly = true)
    public Branding current() {
        return new Branding(name(), logos.updatedAt().orElse(null));
    }

    @Anyone
    @Transactional(readOnly = true)
    public Logo logo() {
        return logos.find().orElseThrow(() -> new NotFoundException("the service desk has no logo"));
    }

    @Transactional
    public Branding rename(String name, User actor) {
        TenantName renamed =
                TenantName.parse(name).orElseThrow(() -> new InvalidInputException("the name is 1 to 100 characters"));
        TenantName previous = name();
        if (!previous.equals(renamed)) {
            tenants.renameCurrent(renamed);
            events.publishEvent(new BrandingChanged(
                    actor,
                    BrandingChanged.Kind.RENAMED,
                    List.of(new SettingChange("name", previous.value(), renamed.value()))));
        }
        return current();
    }

    @Transactional
    public Branding setLogo(Logo logo, User actor) {
        logos.save(logo);
        events.publishEvent(new BrandingChanged(actor, BrandingChanged.Kind.LOGO_CHANGED, List.of()));
        return current();
    }

    @Transactional
    public Branding removeLogo(User actor) {
        if (logos.delete()) {
            events.publishEvent(new BrandingChanged(actor, BrandingChanged.Kind.LOGO_REMOVED, List.of()));
        }
        return current();
    }

    private TenantName name() {
        return tenants.find(CurrentTenant.require())
                .orElseThrow(() -> new IllegalStateException("the current tenant does not exist"))
                .name();
    }
}
