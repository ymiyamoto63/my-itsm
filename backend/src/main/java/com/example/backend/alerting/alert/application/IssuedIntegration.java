package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.AlertIntegration;
import java.net.URI;

public record IssuedIntegration(AlertIntegration integration, URI url) {}
