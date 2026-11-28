package com.example.backend.request.domain;

import java.time.Instant;

public record Activity(Participant actor, ActivityChange change, Instant at) {}
