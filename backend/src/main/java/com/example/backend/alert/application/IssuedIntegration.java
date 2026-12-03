package com.example.backend.alert.application;

import com.example.backend.alert.domain.AlertIntegration;
import java.net.URI;

public record IssuedIntegration(AlertIntegration integration, URI url) {}
