package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.SignUpPolicyChanged;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.AdminOnly;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class SignUpSettings {

    private final SignUpPolicies settings;
    private final ApplicationEventPublisher events;

    public SignUpSettings(SignUpPolicies settings, ApplicationEventPublisher events) {
        this.settings = settings;
        this.events = events;
    }

    @Transactional
    public void set(boolean open, User actor) {
        if (settings.customerSignUpOpen() == open) {
            return;
        }
        settings.setCustomerSignUp(open);
        events.publishEvent(new SignUpPolicyChanged(actor, open));
    }
}
