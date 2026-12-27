package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record RequestKey(ItServiceKey itService, int number) {

    private static final Pattern SHAPE = Pattern.compile("^([A-Z][A-Z0-9]{1,9})-([1-9][0-9]{0,8})$");

    public RequestKey {
        if (number < 1) {
            throw new InvalidInputException("request number must be positive");
        }
    }

    public static RequestKey parse(String value) {
        Matcher matcher = SHAPE.matcher(value);
        if (!matcher.matches()) {
            throw new InvalidInputException("request key must look like IT-12");
        }
        return new RequestKey(new ItServiceKey(matcher.group(1)), Integer.parseInt(matcher.group(2)));
    }

    public static int countIn(org.springframework.jdbc.core.simple.JdbcClient jdbc) {
        return jdbc.sql("SELECT count(*) FROM service_requests")
                .query(Integer.class)
                .single();
    }

    public String value() {
        return itService.value() + "-" + number;
    }
}
