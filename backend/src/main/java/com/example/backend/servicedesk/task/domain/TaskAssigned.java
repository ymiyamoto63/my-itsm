package com.example.backend.servicedesk.task.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.servicedesk.request.domain.ServiceRequest;

public record TaskAssigned(ServiceRequest request, String task, Participant assignee) {}
