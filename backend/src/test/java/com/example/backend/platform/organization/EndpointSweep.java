package com.example.backend.platform.organization;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

final class EndpointSweep {

    private static final Pattern VARIABLE = Pattern.compile("\\{([A-Za-z]+)}");
    private static final Set<String> PUBLIC_WITHOUT_DATA = Set.of("/actuator/health");

    private EndpointSweep() {}

    static List<Endpoint> endpoints(
            RequestMappingHandlerMapping mappings, BiFunction<String, String, String> valueFor) {
        List<Endpoint> endpoints = new ArrayList<>();
        mappings.getHandlerMethods().forEach((info, method) -> {
            if (method.getReturnType().getParameterType().equals(SseEmitter.class)) {
                return;
            }
            for (RequestMethod verb : verbsOf(info)) {
                for (String pattern : info.getPatternValues()) {
                    if (!PUBLIC_WITHOUT_DATA.contains(pattern)) {
                        endpoints.add(new Endpoint(verb, pattern, fill(pattern, valueFor)));
                    }
                }
            }
        });
        return endpoints;
    }

    static MvcTestResult call(MockMvcTester mvc, Endpoint endpoint, RequestPostProcessor as) {
        return call(mvc, endpoint, as, "{}");
    }

    static MvcTestResult call(MockMvcTester mvc, Endpoint endpoint, RequestPostProcessor as, String body) {
        var request = switch (endpoint.verb()) {
            case POST -> mvc.post();
            case PUT -> mvc.put();
            case PATCH -> mvc.patch();
            case DELETE -> mvc.delete();
            default -> mvc.get();
        };
        return request.uri(endpoint.path())
                .with(as)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
    }

    static String body(MvcTestResult result) {
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    static String ownerOf(String before) {
        return before.substring(before.lastIndexOf('/', before.length() - 2) + 1, before.length() - 1);
    }

    private static Set<RequestMethod> verbsOf(RequestMappingInfo info) {
        Set<RequestMethod> verbs = info.getMethodsCondition().getMethods();
        return verbs.isEmpty() ? Set.of(RequestMethod.GET) : verbs;
    }

    static String fill(String pattern, BiFunction<String, String, String> valueFor) {
        StringBuilder path = new StringBuilder();
        Matcher variable = VARIABLE.matcher(pattern);
        while (variable.find()) {
            String before = pattern.substring(0, variable.start());
            variable.appendReplacement(path, Matcher.quoteReplacement(valueFor.apply(variable.group(1), before)));
        }
        variable.appendTail(path);
        return path.toString();
    }

    record Endpoint(RequestMethod verb, String pattern, String path) {

        @Override
        public String toString() {
            return verb + " " + path;
        }
    }
}
