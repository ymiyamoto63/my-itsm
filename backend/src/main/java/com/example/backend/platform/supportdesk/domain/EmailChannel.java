package com.example.backend.platform.supportdesk.domain;

import com.example.backend.platform.identity.domain.EmailAddress;

public record EmailChannel(EmailAddress address, RequestTypeId requestTypeId) {}
