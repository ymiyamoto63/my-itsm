package com.example.backend.platform.itservice.domain;

import com.example.backend.platform.identity.domain.EmailAddress;

public record EmailChannel(EmailAddress address, RequestTypeId requestTypeId) {}
