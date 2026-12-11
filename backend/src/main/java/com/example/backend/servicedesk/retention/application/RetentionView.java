package com.example.backend.servicedesk.retention.application;

import com.example.backend.servicedesk.retention.domain.PurgeCounts;
import com.example.backend.servicedesk.retention.domain.RetentionPolicy;
import org.jspecify.annotations.Nullable;

public record RetentionView(@Nullable RetentionPolicy policy, PurgeCounts due) {}
