package com.example.backend.servicedesk.retention.domain;

public record PurgeCounts(int requests, int attachments, int serviceFiles, int endedCompanies) {}
