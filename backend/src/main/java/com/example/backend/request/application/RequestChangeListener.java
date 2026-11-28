package com.example.backend.request.application;

import com.example.backend.request.domain.RequestKey;
import java.io.IOException;

@FunctionalInterface
public interface RequestChangeListener {

    void changed(RequestKey key) throws IOException;
}
