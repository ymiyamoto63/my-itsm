package com.example.backend.project.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class ClosedProjectListingTest extends ApiTest {

    private static final String PROJECT = "HIDDEN";

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Test
    void noListShowsAProjectTheAgentDoesNotHandle() {
        RequestPostProcessor admin = signedIn("closedlisting.admin@example.com", "管理者", "ADMIN");
        signedIn("closedlisting.member@example.com", "担当", "AGENT");
        RequestPostProcessor outsider = signedIn("closedlisting.outsider@example.com", "部外", "AGENT");
        RequestPostProcessor customer = signedIn("closedlisting.customer@example.com", "お客様", "CUSTOMER");
        assertThat(post("/api/projects", Map.of("key", PROJECT, "name", "隠れた", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String typeId = read(
                post(
                        "/api/projects/" + PROJECT + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        assertThat(post(
                        "/api/projects/" + PROJECT + "/requests",
                        Map.of("requestTypeId", typeId, "summary", "見えない依頼", "details", "", "answers", Map.of()),
                        customer))
                .hasStatus(HttpStatus.CREATED);
        handOnlyTo(PROJECT, List.of("closedlisting.member@example.com"), admin);

        List<String> leaking = mappings.getHandlerMethods().entrySet().stream()
                .filter(entry ->
                        entry.getKey().getMethodsCondition().getMethods().contains(RequestMethod.GET))
                .filter(entry ->
                        !entry.getValue().getReturnType().getParameterType().equals(SseEmitter.class))
                .flatMap(entry -> entry.getKey().getPatternValues().stream())
                .filter(path -> !path.contains("{"))
                .filter(path -> body(get(path, outsider)).contains(PROJECT))
                .sorted()
                .toList();

        assertThat(leaking).isEmpty();
    }
}
