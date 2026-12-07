package com.example.backend.integration.assistant.application;

import com.example.backend.integration.assistant.domain.AssistantSettingChanged;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.SignedIn;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssistantSettings {

    private final AssistantSettingsStore settings;
    private final AssistantAgent agent;
    private final ApplicationEventPublisher events;

    AssistantSettings(AssistantSettingsStore settings, AssistantAgent agent, ApplicationEventPublisher events) {
        this.settings = settings;
        this.agent = agent;
        this.events = events;
    }

    @SignedIn
    @Transactional(readOnly = true)
    public AssistantStatus status() {
        return new AssistantStatus(settings.enabled(), agent.isConnected());
    }

    @AdminOnly
    @Transactional
    public AssistantStatus set(boolean enabled, User actor) {
        if (settings.enabled() != enabled) {
            settings.setEnabled(enabled);
            events.publishEvent(new AssistantSettingChanged(actor, enabled));
        }
        return new AssistantStatus(enabled, agent.isConnected());
    }
}
