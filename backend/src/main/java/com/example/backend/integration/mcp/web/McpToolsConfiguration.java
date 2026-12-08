package com.example.backend.integration.mcp.web;

import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import java.util.List;
import org.springframework.ai.mcp.annotation.spring.SyncMcpAnnotationProviders;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class McpToolsConfiguration {

    @Bean
    List<SyncToolSpecification> itsmToolSpecifications(ItsmTools reading, RequestTools requests) {
        return SyncMcpAnnotationProviders.statelessToolSpecifications(List.of(reading, requests));
    }
}
