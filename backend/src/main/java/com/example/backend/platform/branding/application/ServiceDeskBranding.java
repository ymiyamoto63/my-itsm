package com.example.backend.platform.branding.application;

import com.example.backend.platform.branding.domain.BrandColor;
import com.example.backend.platform.branding.domain.Branding;
import com.example.backend.platform.branding.domain.BrandingChanged;
import com.example.backend.platform.branding.domain.DeskName;
import com.example.backend.platform.branding.domain.Logo;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class ServiceDeskBranding {

    private final DeskNames names;
    private final BrandColors colors;
    private final Logos logos;
    private final ApplicationEventPublisher events;

    public ServiceDeskBranding(DeskNames names, BrandColors colors, Logos logos, ApplicationEventPublisher events) {
        this.names = names;
        this.colors = colors;
        this.logos = logos;
        this.events = events;
    }

    @Anyone
    @Transactional(readOnly = true)
    public Branding current() {
        return new Branding(names.current(), colors.current(), logos.updatedAt().orElse(null));
    }

    @Anyone
    @Transactional(readOnly = true)
    public Logo logo() {
        return logos.find().orElseThrow(() -> new NotFoundException("the service desk has no logo"));
    }

    @Transactional
    public Branding rename(String name, User actor) {
        DeskName renamed =
                DeskName.parse(name).orElseThrow(() -> new InvalidInputException("the name is 1 to 100 characters"));
        DeskName previous = names.current();
        if (!previous.equals(renamed)) {
            names.rename(renamed);
            events.publishEvent(new BrandingChanged(
                    actor,
                    BrandingChanged.Kind.RENAMED,
                    List.of(new SettingChange("name", previous.value(), renamed.value()))));
        }
        return current();
    }

    @Transactional
    public Branding recolor(BrandColor color, User actor) {
        BrandColor previous = colors.current();
        if (previous != color) {
            colors.change(color);
            events.publishEvent(new BrandingChanged(
                    actor,
                    BrandingChanged.Kind.RECOLORED,
                    List.of(new SettingChange("brandColor", previous.name(), color.name()))));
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
}
