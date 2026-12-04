package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.SetupPurpose;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.application.SiteLinks;
import java.net.URI;
import org.springframework.stereotype.Component;

@Component
class SetupLinks {

    private final PasswordSetups setups;
    private final SiteLinks site;

    SetupLinks(PasswordSetups setups, SiteLinks site) {
        this.setups = setups;
        this.site = site;
    }

    URI issue(UserId user, SetupPurpose purpose) {
        SecretToken token = SecretToken.generate();
        setups.issue(user, token, purpose.validity());
        return site.link("account-setup/" + token.value());
    }
}
