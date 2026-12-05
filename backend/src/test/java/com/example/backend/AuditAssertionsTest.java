package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class AuditAssertionsTest {

    private static final String UNSCOPED_CHANGES = "$.entries[*].changes";

    @Test
    void auditChangesAreReadFromTheEntryOfTheTestsOwnSubject() throws IOException {
        List<Path> unscoped;
        try (Stream<Path> files = Files.walk(Path.of("src/test/java"))) {
            unscoped = files.filter(file -> file.toString().endsWith(".java"))
                    .filter(file -> !file.endsWith("AuditAssertionsTest.java"))
                    .filter(AuditAssertionsTest::readsUnscopedChanges)
                    .toList();
        }

        assertThat(unscoped)
                .as("changes of every audit entry also match entries that earlier runs left in the shared database")
                .isEmpty();
    }

    private static boolean readsUnscopedChanges(Path file) {
        try {
            return Files.readString(file).contains(UNSCOPED_CHANGES);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
