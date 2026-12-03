package com.example.backend.task.domain;

import com.example.backend.request.domain.RequestKey;

public record TaskEntry(RequestTask task, RequestKey request, String summary) {}
