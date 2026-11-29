package com.example.backend.notification.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record NoticeTemplate(boolean enabled, String subject, String body) {

    public static final int SUBJECT_LIMIT = 200;
    public static final int BODY_LIMIT = 5000;
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{\\s*([a-z]+)\\s*}}");

    public NoticeTemplate {
        subject = Text.required(subject, "subject", SUBJECT_LIMIT);
        if (body.isBlank() || body.length() > BODY_LIMIT) {
            throw new InvalidInputException("a body has 1 to " + BODY_LIMIT + " characters");
        }
    }

    public NoticeTemplate withEnabled(boolean on) {
        return new NoticeTemplate(on, subject, body);
    }

    public NoticeTemplate checkedFor(CustomerEvent event) {
        Set<String> unknown = Stream.of(subject, body)
                .flatMap(text -> PLACEHOLDER.matcher(text).results().map(match -> match.group(1)))
                .filter(name -> !event.placeholders().contains(name))
                .collect(Collectors.toCollection(TreeSet::new));
        if (!unknown.isEmpty()) {
            throw new InvalidInputException("unknown placeholders: " + String.join(", ", unknown));
        }
        return this;
    }

    public String renderSubject(Map<String, String> values) {
        return render(subject, values);
    }

    public String renderBody(Map<String, String> values) {
        return render(body, values);
    }

    private static String render(String text, Map<String, String> values) {
        return PLACEHOLDER
                .matcher(text)
                .replaceAll(match -> Matcher.quoteReplacement(values.getOrDefault(match.group(1), "")));
    }
}
