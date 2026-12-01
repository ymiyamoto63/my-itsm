package com.example.backend.project.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class AgentScopeCoverageTest extends ApiTest {

    private static final Pattern KEY_VARIABLE = Pattern.compile("\\{(key|projectKey|requestKey)}");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Test
    void everyEndpointNamedByAProjectOrRequestKeyIsCheckedForTheAgentsProjects() {
        List<String> unchecked = mappings.getHandlerMethods().keySet().stream()
                .flatMap(info -> info.getPatternValues().stream())
                .filter(path -> KEY_VARIABLE.matcher(path).find())
                .filter(path -> AgentScopeInterceptor.projectOf(KEY_VARIABLE
                                .matcher(path)
                                .replaceAll(path.startsWith("/api/requests/") ? "AB-1" : "AB"))
                        .isEmpty())
                .sorted()
                .toList();

        assertThat(unchecked).isEmpty();
    }
}
