package com.example.backend.platform.project.domain;

import com.example.backend.platform.identity.domain.EmailAddress;

public record EmailChannel(EmailAddress address, RequestTypeId requestTypeId) {}
