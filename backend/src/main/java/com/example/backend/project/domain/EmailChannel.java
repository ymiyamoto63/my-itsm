package com.example.backend.project.domain;

import com.example.backend.identity.domain.EmailAddress;

public record EmailChannel(EmailAddress address, RequestTypeId requestTypeId) {}
