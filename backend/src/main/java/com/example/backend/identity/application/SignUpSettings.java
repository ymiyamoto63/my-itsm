package com.example.backend.identity.application;

import com.example.backend.shared.application.AdminOnly;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class SignUpSettings {

    private final SiteSettings settings;

    public SignUpSettings(SiteSettings settings) {
        this.settings = settings;
    }

    @Transactional
    public void set(boolean open) {
        settings.setCustomerSignUp(open);
    }
}
