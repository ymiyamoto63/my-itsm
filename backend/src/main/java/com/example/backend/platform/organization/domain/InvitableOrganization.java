package com.example.backend.platform.organization.domain;

import org.jspecify.annotations.Nullable;

public record InvitableOrganization(
        Organization organization, @Nullable String companyName) {}
