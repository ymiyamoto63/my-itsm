package com.example.backend.alert.domain;

import com.example.backend.identity.domain.UserId;
import java.util.List;

public record AlertRaised(Alert alert, List<UserId> recipients) {}
