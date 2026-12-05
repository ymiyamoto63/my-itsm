package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class TestSupportDeskKeysTest {

    private static final Pattern GENERATED_KEY =
            Pattern.compile("[kK]ey\\w* = \"([A-Z]+)\" \\+ [^;+]+(?:\\+ \"([A-Z]*)\")?;");

    record KeyShape(String prefix, String suffix) {}

    record Use(KeyShape shape, Path file) {}

    @Test
    void testsThatGenerateSupportDeskKeysUseTheirOwnPrefix() throws IOException {
        Map<KeyShape, List<Path>> filesByShape;
        try (Stream<Path> files = Files.walk(Path.of("src/test/java"))) {
            filesByShape = files.filter(file -> file.toString().endsWith(".java"))
                    .flatMap(TestSupportDeskKeysTest::uses)
                    .collect(Collectors.groupingBy(Use::shape, Collectors.mapping(Use::file, Collectors.toList())));
        }

        assertThat(filesByShape).isNotEmpty();
        assertThat(filesByShape)
                .as(
                        "a supportDesk key prefix used by more than one test class collides when the tests share a database")
                .allSatisfy((shape, files) -> assertThat(files).hasSize(1));
    }

    private static Stream<Use> uses(Path file) {
        try {
            Matcher matcher = GENERATED_KEY.matcher(Files.readString(file));
            return matcher.results()
                    .map(result -> new Use(
                            new KeyShape(result.group(1), result.group(2) == null ? "" : result.group(2)), file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
