package com.example.backend.servicedesk.request.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

public record Labels(List<Label> values) {

    public static final int MAX_PER_REQUEST = 10;

    public Labels {
        values = values.stream().distinct().sorted().toList();
        if (values.size() > MAX_PER_REQUEST) {
            throw new InvalidInputException("a request can have at most " + MAX_PER_REQUEST + " labels");
        }
    }

    public static Labels of(Collection<String> values) {
        return new Labels(values.stream().map(Label::new).toList());
    }

    public static Labels parse(String text) {
        return of(
                Arrays.stream(text.split(" ")).filter(value -> !value.isEmpty()).toList());
    }

    public boolean accepts(Label label) {
        return values.contains(label) || values.size() < MAX_PER_REQUEST;
    }

    public Labels with(Label label) {
        return new Labels(Stream.concat(values.stream(), Stream.of(label)).toList());
    }

    public Labels without(Label label) {
        return new Labels(values.stream().filter(value -> !value.equals(label)).toList());
    }

    public List<String> names() {
        return values.stream().map(Label::value).toList();
    }

    public String text() {
        return String.join(" ", names());
    }
}
