package com.example.backend.identity.domain;

import java.net.URI;

public record AdministratorInvited(User invited, URI link) {}
