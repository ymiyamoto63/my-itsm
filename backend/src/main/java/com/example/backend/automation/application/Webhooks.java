package com.example.backend.automation.application;

import java.net.URI;

public interface Webhooks {

    void post(URI url, Object payload);
}
