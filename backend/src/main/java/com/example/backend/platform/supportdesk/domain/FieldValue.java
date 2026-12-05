package com.example.backend.platform.supportdesk.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class FieldValue {

    public static final int SHORT_TEXT_LIMIT = 255;
    public static final int LONG_TEXT_LIMIT = 10_000;
    public static final int MAX_INTEGER_DIGITS = 15;
    public static final int MAX_FRACTION_DIGITS = 6;
    public static final String CHECKED = "true";

    private static final Pattern FOUR_DIGIT_YEAR_DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

    private FieldValue() {}

    public static String accept(FieldKind kind, String label, List<String> options, String raw) {
        return switch (kind) {
            case SHORT_TEXT -> Text.optional(raw, label, SHORT_TEXT_LIMIT);
            case LONG_TEXT -> Text.optional(raw, label, LONG_TEXT_LIMIT);
            case SELECT -> chosen(label, options, raw.strip());
            case MULTI_SELECT -> chosenAll(label, options, raw);
            case DATE -> date(label, raw.strip());
            case NUMBER -> number(label, raw.strip());
            case CHECKBOX -> checked(label, raw.strip());
            case USER -> user(label, raw.strip());
        };
    }

    private static String chosen(String label, List<String> options, String value) {
        if (!value.isEmpty() && !options.contains(value)) {
            throw new InvalidInputException(label + " must be one of its options");
        }
        return value;
    }

    public static List<String> choices(String value) {
        return Arrays.stream(value.split("\n"))
                .map(String::strip)
                .filter(choice -> !choice.isEmpty())
                .toList();
    }

    private static String chosenAll(String label, List<String> options, String raw) {
        List<String> chosen = choices(raw);
        if (!options.containsAll(chosen)) {
            throw new InvalidInputException(label + " must be some of its options");
        }
        return options.stream().filter(chosen::contains).collect(Collectors.joining("\n"));
    }

    private static String date(String label, String value) {
        if (value.isEmpty()) {
            return "";
        }
        InvalidInputException notADate = new InvalidInputException(label + " must be a date like 2026-12-31");
        if (!FOUR_DIGIT_YEAR_DATE.matcher(value).matches()) {
            throw notADate;
        }
        try {
            return LocalDate.parse(value).toString();
        } catch (DateTimeParseException e) {
            throw notADate;
        }
    }

    private static String number(String label, String value) {
        if (value.isEmpty()) {
            return "";
        }
        BigDecimal number;
        try {
            number = new BigDecimal(value.replace(",", "")).stripTrailingZeros();
        } catch (NumberFormatException e) {
            throw new InvalidInputException(label + " must be a number");
        }
        if (number.precision() - number.scale() > MAX_INTEGER_DIGITS || number.scale() > MAX_FRACTION_DIGITS) {
            throw new InvalidInputException(label + " has too many digits");
        }
        return number.toPlainString();
    }

    private static String user(String label, String value) {
        if (value.isEmpty()) {
            return "";
        }
        try {
            return UUID.fromString(value).toString();
        } catch (IllegalArgumentException e) {
            throw new InvalidInputException(label + " must be a user");
        }
    }

    private static String checked(String label, String value) {
        if (!value.isEmpty() && !value.equals(CHECKED)) {
            throw new InvalidInputException(label + " must be checked or left empty");
        }
        return value;
    }
}
