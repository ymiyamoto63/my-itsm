package com.example.backend.task.domain;

import com.example.backend.identity.domain.Participant;
import com.example.backend.request.domain.ServiceRequest;

public record TaskAssigned(ServiceRequest request, String task, Participant assignee) {}
