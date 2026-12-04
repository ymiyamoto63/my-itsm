package com.example.backend.servicedesk.request.application;

import com.example.backend.servicedesk.request.domain.RequestKey;
import java.io.IOException;

@FunctionalInterface
public interface RequestChangeListener {

    void changed(RequestKey key) throws IOException;
}
