package com.example.backend.platform.organization.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.shared.application.SignedIn;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class CustomerOrganizations {

    private final Organizations organizations;

    public CustomerOrganizations(Organizations organizations) {
        this.organizations = organizations;
    }

    @Transactional(readOnly = true)
    public List<Organization> mine(User viewer) {
        return organizations.findByMember(viewer.id());
    }
}
