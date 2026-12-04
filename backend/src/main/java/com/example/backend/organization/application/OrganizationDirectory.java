package com.example.backend.organization.application;

import com.example.backend.organization.domain.Organization;
import com.example.backend.shared.application.StaffOnly;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class OrganizationDirectory {

    private final Organizations organizations;

    public OrganizationDirectory(Organizations organizations) {
        this.organizations = organizations;
    }

    @Transactional(readOnly = true)
    public List<Organization> list() {
        return organizations.findAll();
    }
}
