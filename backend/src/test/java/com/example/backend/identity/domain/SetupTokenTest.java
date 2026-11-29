package com.example.backend.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SetupTokenTest {

    @Test
    void generatesUnguessableUrlSafeTokens() {
        SetupToken first = SetupToken.generate();
        SetupToken second = SetupToken.generate();

        assertThat(first.value()).matches("[A-Za-z0-9_-]{43}");
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void storesOnlyTheSha256OfTheToken() {
        assertThat(new SetupToken("abc").hash())
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void neverPrintsTheToken() {
        assertThat(new SetupToken("abc")).hasToString("SetupToken[hidden]");
    }
}
