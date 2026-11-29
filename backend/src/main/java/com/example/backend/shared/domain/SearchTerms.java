package com.example.backend.shared.domain;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

public record SearchTerms(String query) {

    private static final Pattern WORD = Pattern.compile("\\S+");
    private static final int MAX_TERMS = 10;
    private static final int MAX_LENGTH = 200;

    public SearchTerms {
        query = query.strip();
        if (query.length() > MAX_LENGTH) {
            throw new InvalidInputException("search must be at most " + MAX_LENGTH + " characters");
        }
        if (words(query).size() > MAX_TERMS) {
            throw new InvalidInputException("search must have at most " + MAX_TERMS + " words");
        }
    }

    public static SearchTerms none() {
        return new SearchTerms("");
    }

    public List<String> terms() {
        return words(query);
    }

    private static List<String> words(String query) {
        String normalized = Normalizer.normalize(query, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        return WORD.matcher(normalized)
                .results()
                .map(MatchResult::group)
                .distinct()
                .toList();
    }
}
