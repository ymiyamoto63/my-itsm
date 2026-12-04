package com.example.backend.platform.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SecretTokenTest {

    @Test
    void generatesUnguessableUrlSafeTokens() {
        SecretToken first = SecretToken.generate();
        SecretToken second = SecretToken.generate();

        assertThat(first.value()).matches("[A-Za-z0-9_-]{43}");
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void storesOnlyTheSha256OfTheToken() {
        assertThat(new SecretToken("abc").hash())
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void neverPrintsTheToken() {
        assertThat(new SecretToken("abc")).hasToString("SecretToken[hidden]");
    }
}
