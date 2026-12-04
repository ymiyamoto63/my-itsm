package com.example.backend.alerting.alert.domain;

import com.example.backend.platform.identity.domain.UserId;
import java.util.List;

public record AlertRaised(Alert alert, List<UserId> recipients) {}
