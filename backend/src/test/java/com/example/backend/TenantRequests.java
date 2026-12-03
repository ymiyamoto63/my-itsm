package com.example.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;

@TestConfiguration(proxyBeanMethods = false)
class TenantRequests {

    @Bean
    MockMvcBuilderCustomizer requestsGoToTheDefaultTenant() {
        return builder -> builder.defaultRequest(get("/").with(ApiTest.inTenant(ApiTest.DEFAULT_TENANT_SLUG)));
    }
}
