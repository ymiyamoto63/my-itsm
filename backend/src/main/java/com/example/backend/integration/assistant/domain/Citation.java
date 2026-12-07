package com.example.backend.integration.assistant.domain;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public record Citation(int n, String title, String path) {

    private static final Pattern MARKER = Pattern.compile("\\[(\\d{1,3})]");
    private static final Pattern APP_PATH = Pattern.compile("/(?!/)[A-Za-z0-9/_.\\-]*");

    public static List<Citation> of(String answer, List<SearchResult> results) {
        Map<Integer, SearchResult> byNumber = results.stream()
                .filter(result -> APP_PATH.matcher(result.path()).matches())
                .collect(Collectors.toMap(SearchResult::n, Function.identity(), (first, second) -> first));
        Set<Integer> cited = new LinkedHashSet<>();
        Matcher marker = MARKER.matcher(answer);
        while (marker.find()) {
            cited.add(Integer.parseInt(marker.group(1)));
        }
        List<Citation> citations = new ArrayList<>();
        for (int n : cited) {
            SearchResult result = byNumber.get(n);
            if (result != null) {
                citations.add(new Citation(n, result.title(), result.path()));
            }
        }
        return List.copyOf(citations);
    }
}
