package com.example.backend.platform.supportdesk.domain;

import com.example.backend.platform.identity.domain.User;

public record SupportDeskCreated(SupportDesk supportDesk, User creator) {}
