package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class MetricsTagsTest extends ApiTest {

    private static final int OTHER_URI_TAGS = 10;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Value("${management.metrics.web.server.max-uri-tags}")
    private int maxUriTags;

    @Test
    void everyEndpointFitsInTheRequestMetrics() {
        Set<String> uris = mappings.getHandlerMethods().keySet().stream()
                .flatMap(info -> info.getPatternValues().stream())
                .collect(Collectors.toSet());

        assertThat(uris.size() + OTHER_URI_TAGS)
                .as("request metrics drop the URIs after the first %d", maxUriTags)
                .isLessThanOrEqualTo(maxUriTags);
    }
}
