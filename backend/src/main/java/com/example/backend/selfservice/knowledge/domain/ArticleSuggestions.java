package com.example.backend.selfservice.knowledge.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public final class ArticleSuggestions {

    private static final Pattern WORD = Pattern.compile("\\S+");
    private static final int MAX_LENGTH = 255;
    private static final int LIMIT = 3;
    private static final int TITLE_WEIGHT = 3;

    private ArticleSuggestions() {}

    public static List<Article> forText(String text, List<Article> candidates) {
        if (text.length() > MAX_LENGTH) {
            throw new InvalidInputException("text must be at most " + MAX_LENGTH + " characters");
        }
        Set<String> wanted = bigrams(text);
        return candidates.stream()
                .filter(Article::published)
                .map(article -> new Match(article, wanted))
                .filter(Match::isRelevant)
                .sorted(Comparator.comparingInt(Match::score)
                        .reversed()
                        .thenComparing(match -> match.article().updatedAt(), Comparator.reverseOrder()))
                .limit(LIMIT)
                .map(Match::article)
                .toList();
    }

    private record Match(Article article, int wanted, int inTitle, int inBody, int covered) {

        Match(Article article, Set<String> wanted) {
            this(article, wanted, bigrams(article.title()), bigrams(article.body()));
        }

        private Match(Article article, Set<String> wanted, Set<String> title, Set<String> body) {
            this(article, wanted.size(), countIn(wanted, title), countIn(wanted, body), (int) wanted.stream()
                    .filter(gram -> title.contains(gram) || body.contains(gram))
                    .count());
        }

        boolean isRelevant() {
            return covered >= 2 && covered * 10 >= wanted * 3;
        }

        int score() {
            return TITLE_WEIGHT * inTitle + inBody;
        }
    }

    private static int countIn(Set<String> wanted, Set<String> grams) {
        return (int) wanted.stream().filter(grams::contains).count();
    }

    private static Set<String> bigrams(String text) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        return WORD.matcher(normalized)
                .results()
                .map(MatchResult::group)
                .flatMap(word -> {
                    int[] points = word.codePoints().toArray();
                    return IntStream.range(1, points.length).mapToObj(i -> new String(points, i - 1, 2));
                })
                .collect(Collectors.toCollection(HashSet::new));
    }
}
