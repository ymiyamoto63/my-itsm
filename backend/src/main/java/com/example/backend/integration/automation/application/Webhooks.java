package com.example.backend.integration.automation.application;

import java.net.URI;

public interface Webhooks {

    boolean accepts(URI url);

    void post(URI url, Object payload);
}
