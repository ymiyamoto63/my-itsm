package com.example.backend.platform.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class ClientCredentialsTest {

    @Test
    void readsTheIdAndSecretOfABasicHeader() {
        assertThat(ClientCredentials.fromBasic(basic("app%3A1:s:e"))).contains(new ClientCredentials("app:1", "s:e"));
        assertThat(ClientCredentials.fromBasic(basic(":secret"))).contains(new ClientCredentials("", "secret"));
    }

    @Test
    void ignoresHeadersThatAreNotBasicCredentials() {
        assertThat(ClientCredentials.fromBasic(null)).isEmpty();
        assertThat(ClientCredentials.fromBasic("Bearer abc")).isEmpty();
        assertThat(ClientCredentials.fromBasic(basic("no-colon"))).isEmpty();
        assertThat(ClientCredentials.fromBasic("Basic %%%")).isEmpty();
    }

    private static String basic(String pair) {
        return "Basic " + Base64.getEncoder().encodeToString(pair.getBytes(StandardCharsets.UTF_8));
    }
}
