package com.example.backend.platform.itservice.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ValueConstants;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class ClosedItServiceListingTest extends ApiTest {

    private static final String SERVICE = "HIDDEN";
    private static final String LABEL = "closedonlylabel";
    private static final Instant NOW = Instant.parse("2099-06-01T00:00:00Z");
    private static final Map<String, String> REQUIRED_PARAMS = Map.of(
            "/api/change-freezes",
            "?from=" + NOW.minus(1, ChronoUnit.DAYS) + "&to=" + NOW.plus(3, ChronoUnit.DAYS),
            "/api/changes",
            "?from=" + NOW.minus(1, ChronoUnit.DAYS) + "&to=" + NOW.plus(3, ChronoUnit.DAYS),
            "/api/sla",
            "?requests=" + SERVICE + "-1," + SERVICE + "-2," + SERVICE + "-3," + SERVICE + "-4",
            "/api/tasks",
            "?view=MINE",
            "/api/customer-reports/mine",
            "?from=2099-06-01&to=2099-06-30",
            "/api/oauth/authorizations",
            "?client_id=unknown&redirect_uri=https://example.com/cb&response_type=code&code_challenge=x"
                    + "&code_challenge_method=S256");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Test
    void noListShowsAItServiceTheAgentDoesNotHandle() {
        RequestPostProcessor admin = signedIn("closedlisting.admin@example.com", "管理者", "ADMIN");
        RequestPostProcessor member = signedIn("closedlisting.member@example.com", "担当", "AGENT");
        RequestPostProcessor outsider = signedIn("closedlisting.outsider@example.com", "部外", "AGENT");
        RequestPostProcessor customer = signedIn("closedlisting.customer@example.com", "お客様", "CUSTOMER");
        assertThat(post("/api/services", Map.of("key", SERVICE, "name", "隠れた", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String request = submit(type("相談", "SERVICE_REQUEST", admin), "見えない依頼", customer);
        String incident = submit(type("障害", "INCIDENT", admin), "見えない障害", customer);
        String problem = submit(type("問題", "PROBLEM", admin), "見えない問題", member);
        String change = submit(type("変更", "CHANGE", admin), "見えない変更", member);
        assertThat(put("/api/requests/" + request + "/labels", Map.of("labels", List.of(LABEL)), member))
                .hasStatusOk();
        assertThat(put("/api/requests/" + incident + "/major-incident", Map.of(), member))
                .hasStatusOk();
        assertThat(put(
                        "/api/requests/" + problem + "/problem-record",
                        Map.of("rootCause", "", "workaround", "見えない回避策", "knownError", true),
                        member))
                .hasStatusOk();
        assertThat(put(
                        "/api/requests/" + change + "/change-record",
                        Map.of(
                                "type",
                                "NORMAL",
                                "rollbackPlan",
                                "",
                                "plan",
                                Map.of(
                                        "risk",
                                        "LOW",
                                        "start",
                                        NOW.plus(1, ChronoUnit.HOURS).toString(),
                                        "end",
                                        NOW.plus(2, ChronoUnit.HOURS).toString())),
                        member))
                .hasStatusOk();
        Map<String, Object> task = new HashMap<>();
        task.put("title", "見えないタスク");
        task.put("assigneeId", idOf("closedlisting.outsider@example.com"));
        assertThat(post("/api/requests/" + request + "/tasks", task, member)).hasStatus(HttpStatus.CREATED);
        assertThat(body(get("/api/tasks?view=MINE", outsider))).contains(SERVICE);
        handOnlyTo(SERVICE, List.of("closedlisting.member@example.com"), admin);

        List<String> paths = lists().map(this::callable).toList();
        assertThat(paths)
                .contains("/api/major-incidents", "/api/known-errors", "/api/labels")
                .containsAll(REQUIRED_PARAMS.keySet().stream()
                        .map(path -> path + REQUIRED_PARAMS.get(path))
                        .toList());
        assertThat(paths.stream()
                        .filter(path -> body(get(path, member)).contains(SERVICE))
                        .toList())
                .contains("/api/major-incidents", "/api/known-errors");
        assertThat(body(get("/api/labels", member))).contains(LABEL);

        List<String> leaking = paths.stream()
                .filter(path -> {
                    String body = body(get(path, outsider));
                    return body.contains(SERVICE) || body.contains(LABEL);
                })
                .sorted()
                .toList();

        assertThat(leaking).isEmpty();
    }

    private Stream<String> lists() {
        return mappings.getHandlerMethods().entrySet().stream()
                .filter(entry ->
                        entry.getKey().getMethodsCondition().getMethods().contains(RequestMethod.GET))
                .filter(entry ->
                        !entry.getValue().getReturnType().getParameterType().equals(SseEmitter.class))
                .flatMap(entry -> entry.getKey().getPatternValues().stream()
                        .filter(path -> !path.contains("{"))
                        .filter(path -> !needsParams(entry.getValue()) || REQUIRED_PARAMS.containsKey(path)));
    }

    private String callable(String path) {
        return path + REQUIRED_PARAMS.getOrDefault(path, "");
    }

    private static boolean needsParams(HandlerMethod method) {
        return Arrays.stream(method.getMethodParameters())
                .map(parameter -> parameter.getParameterAnnotation(RequestParam.class))
                .anyMatch(param -> param != null
                        && param.required()
                        && param.defaultValue().equals(ValueConstants.DEFAULT_NONE));
    }

    @Test
    void everyListThatNeedsParametersIsCalledWithThem() {
        List<String> needing = mappings.getHandlerMethods().entrySet().stream()
                .filter(entry ->
                        entry.getKey().getMethodsCondition().getMethods().contains(RequestMethod.GET))
                .filter(entry -> needsParams(entry.getValue()))
                .map(Map.Entry::getKey)
                .map(RequestMappingInfo::getPatternValues)
                .flatMap(patterns -> patterns.stream().filter(path -> !path.contains("{")))
                .sorted()
                .toList();

        assertThat(needing).containsExactlyInAnyOrderElementsOf(REQUIRED_PARAMS.keySet());
    }

    private String type(String name, String category, RequestPostProcessor admin) {
        return read(
                post(
                        "/api/services/" + SERVICE + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()),
                        admin),
                "$.id");
    }

    private String submit(String typeId, String summary, RequestPostProcessor as) {
        var created = post(
                "/api/services/" + SERVICE + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
