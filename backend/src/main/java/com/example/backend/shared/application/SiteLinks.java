package com.example.backend.shared.application;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class SiteLinks {

    private final URI root;

    SiteLinks(@Value("${app.base-url}") URI baseUrl) {
        this.root = baseUrl.resolve("/");
    }

    public URI link(String path) {
        return root.resolve(path);
    }
}
