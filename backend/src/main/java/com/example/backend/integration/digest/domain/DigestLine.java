package com.example.backend.integration.digest.domain;

import com.example.backend.servicedesk.request.domain.RequestKey;

public record DigestLine(RequestKey key, String summary, SlaMark mark) {}
