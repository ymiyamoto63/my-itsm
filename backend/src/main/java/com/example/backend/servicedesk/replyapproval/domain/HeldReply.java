package com.example.backend.servicedesk.replyapproval.domain;

import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ServiceRequest;

public record HeldReply(ServiceRequest request, Activity reply) {}
