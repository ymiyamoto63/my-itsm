package com.example.backend;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.method.HandlerMethod;

@TestConfiguration(proxyBeanMethods = false)
public class UnmappedRequests {

    @Bean
    MockMvcBuilderCustomizer failOnUnmappedRequests() {
        return builder -> builder.alwaysDo(UnmappedRequests::requireAnEndpoint);
    }

    static void requireAnEndpoint(MvcResult result) {
        int status = result.getResponse().getStatus();
        boolean notFoundByAnEndpoint =
                status == HttpStatus.NOT_FOUND.value() && result.getHandler() instanceof HandlerMethod;
        boolean unmapped = status == HttpStatus.METHOD_NOT_ALLOWED.value()
                || (status == HttpStatus.NOT_FOUND.value() && !notFoundByAnEndpoint);
        if (unmapped) {
            throw new AssertionError("no endpoint serves " + result.getRequest().getMethod() + " "
                    + result.getRequest().getRequestURI()
                    + ", so a test that expects it to refuse would pass whatever the endpoint does");
        }
    }
}
