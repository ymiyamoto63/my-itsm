package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class SqlListParameterTest {

    private static final Path MAIN_SOURCES = Path.of("src/main/java");
    private static final Pattern EXPANDED_LIST = Pattern.compile("(?i)\\bIN\\s*\\(\\s*:\\w+\\s*\\)");

    @Test
    void listsArePassedAsOneArrayParameter() throws IOException {
        assertThat(expandedLists(MAIN_SOURCES))
                .as("IN (:list) expands to one parameter per element and fails beyond 65,535; use = ANY(:array)")
                .isEmpty();
    }

    @Test
    void findsEverySpellingOfAnExpandedList() {
        assertThat(List.of("WHERE id IN (:ids)", "WHERE id in(:ids)", "AND role IN ( :roles )"))
                .allMatch(line -> EXPANDED_LIST.matcher(line).find());
        assertThat(List.of(
                        "WHERE id = ANY(:ids)",
                        "WHERE id IN (SELECT id FROM teams)",
                        "WHERE plan_id IN (\" + plans + \")"))
                .noneMatch(line -> EXPANDED_LIST.matcher(line).find());
    }

    private static List<String> expandedLists(Path root) throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(file -> file.toString().endsWith(".java"))
                    .flatMap(SqlListParameterTest::expandedListsIn)
                    .toList();
        }
    }

    private static Stream<String> expandedListsIn(Path file) {
        try {
            List<String> lines = Files.readAllLines(file);
            return IntStream.range(0, lines.size())
                    .filter(i -> EXPANDED_LIST.matcher(lines.get(i)).find())
                    .mapToObj(i -> file + ":" + (i + 1) + ": " + lines.get(i).strip());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
