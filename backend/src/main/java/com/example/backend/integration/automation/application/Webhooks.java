package com.example.backend.integration.automation.application;

import java.net.URI;

public interface Webhooks {

    void post(URI url, Object payload);
}
