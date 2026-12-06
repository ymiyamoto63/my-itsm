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

class SqlClockTest {

    private static final Path MAIN_SOURCES = Path.of("src/main/java");
    private static final Pattern DATABASE_CLOCK = Pattern.compile("(?i:\\bcurrent_(?:timestamp|date|time)\\b)"
            + "|\\b(?:localtimestamp|LOCALTIMESTAMP|localtime|LOCALTIME)\\b"
            + "|(?<![.\\w])(?i:now|clock_timestamp|statement_timestamp|transaction_timestamp)\\(\\)");

    @Test
    void sqlTakesTheTimeFromTheClockBean() throws IOException {
        assertThat(usesOfTheDatabaseClock(MAIN_SOURCES)).isEmpty();
    }

    @Test
    void findsEverySpellingOfTheDatabaseClock() {
        assertThat(List.of(
                        "SET updated_at = now()",
                        "WHERE expires_at > NOW()",
                        "VALUES (current_timestamp)",
                        "WHERE day = CURRENT_DATE",
                        "SELECT localtimestamp",
                        "SELECT clock_timestamp()",
                        "SELECT statement_timestamp()",
                        "SELECT transaction_timestamp()"))
                .allMatch(line -> DATABASE_CLOCK.matcher(line).find());
        assertThat(List.of(
                        "Instant now = clock.instant();",
                        "LocalDate.now(clock)",
                        "OffsetDateTime.now(clock)",
                        "import java.time.LocalTime;",
                        "SET updated_at = :now"))
                .noneMatch(line -> DATABASE_CLOCK.matcher(line).find());
    }

    private static List<String> usesOfTheDatabaseClock(Path root) throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(file -> file.toString().endsWith(".java"))
                    .flatMap(SqlClockTest::usesIn)
                    .toList();
        }
    }

    private static Stream<String> usesIn(Path file) {
        try {
            List<String> lines = Files.readAllLines(file);
            return IntStream.range(0, lines.size())
                    .filter(i -> DATABASE_CLOCK.matcher(lines.get(i)).find())
                    .mapToObj(i -> file + ":" + (i + 1) + ": " + lines.get(i).strip());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
