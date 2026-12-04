package com.example.backend.platform.identity.domain;

import java.net.URI;

public record InvitationIssued(User invited, User inviter, URI link) {}
