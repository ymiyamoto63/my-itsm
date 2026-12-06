package com.example.backend;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.testcontainers.utility.DockerImageName;

final class ComposeImages {

    private static final Path COMPOSE = Path.of("../compose.yaml");
    private static final String IMAGE = "image: ";

    private ComposeImages() {}

    static DockerImageName of(String repository) {
        return DockerImageName.parse(imageOf(compose(), repository));
    }

    static String imageOf(String compose, String repository) {
        String prefix = IMAGE + repository + ":";
        return compose.lines()
                .map(String::strip)
                .filter(line -> line.startsWith(prefix))
                .map(line -> line.substring(IMAGE.length()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("compose.yaml has no " + repository + " image"));
    }

    private static String compose() {
        try {
            return Files.readString(COMPOSE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
