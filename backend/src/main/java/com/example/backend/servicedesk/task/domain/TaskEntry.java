package com.example.backend.servicedesk.task.domain;

import com.example.backend.servicedesk.request.domain.RequestKey;

public record TaskEntry(RequestTask task, RequestKey request, String summary) {}
