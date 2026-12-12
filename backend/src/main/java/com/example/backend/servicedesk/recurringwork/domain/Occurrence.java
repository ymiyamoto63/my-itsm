package com.example.backend.servicedesk.recurringwork.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record Occurrence(LocalDate scheduledFor, LocalDateTime at) {}
