package com.example.backend.identity.application;

import com.example.backend.identity.domain.SecretToken;
import com.example.backend.identity.domain.SetupPurpose;
import com.example.backend.identity.domain.UserId;
import com.example.backend.tenant.application.TenantSite;
import java.net.URI;
import org.springframework.stereotype.Component;

@Component
class SetupLinks {

    private final PasswordSetups setups;
    private final TenantSite site;

    SetupLinks(PasswordSetups setups, TenantSite site) {
        this.setups = setups;
        this.site = site;
    }

    URI issue(UserId user, SetupPurpose purpose) {
        SecretToken token = SecretToken.generate();
        setups.issue(user, token, purpose.validity());
        return site.link("account-setup/" + token.value());
    }
}
