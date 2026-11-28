package com.example.backend.knowledge.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

public record ArticleSearch(List<String> terms) {

    private static final Pattern WORD = Pattern.compile("\\S+");
    private static final int MAX_TERMS = 10;
    private static final int MAX_LENGTH = 200;

    public ArticleSearch {
        terms = List.copyOf(terms);
    }

    public static ArticleSearch everything() {
        return new ArticleSearch(List.of());
    }

    public static ArticleSearch parse(String query) {
        if (query.length() > MAX_LENGTH) {
            throw new InvalidInputException("search must be at most " + MAX_LENGTH + " characters");
        }
        String normalized = Normalizer.normalize(query, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        List<String> terms = WORD.matcher(normalized)
                .results()
                .map(MatchResult::group)
                .distinct()
                .toList();
        if (terms.size() > MAX_TERMS) {
            throw new InvalidInputException("search must have at most " + MAX_TERMS + " words");
        }
        return new ArticleSearch(terms);
    }
}
