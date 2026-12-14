package com.example.backend.platform.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.shared.domain.InvalidInputException;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class OAuthClientTest {

    @Test
    @Requirement(id = "R69-0-174")
    void acceptsHttpsLoopbackAndPrivateUseRedirects() {
        assertThat(OAuthClient.redirectUrisOf(List.of(
                        "https://copilot.example.com/redirect",
                        "http://localhost:33418/callback",
                        "http://127.0.0.1/cb",
                        "http://[::1]:8000/cb",
                        "com.example.app:/oauth")))
                .hasSize(5);
    }

    @Test
    @Requirement(id = "R69-0-174")
    void refusesRedirectsThatCouldLeakTheCode() {
        for (String uri : List.of(
                "http://evil.example/cb",
                "https://evil.example/cb#fragment",
                "javascript:alert(1)",
                "/relative",
                "https:///no-host",
                "http:///no-host",
                "not a uri",
                "https://example.com/" + "a".repeat(2000))) {
            assertThatThrownBy(() -> OAuthClient.redirectUrisOf(List.of(uri)))
                    .as(uri)
                    .isInstanceOf(InvalidInputException.class);
        }
    }

    @Test
    @Requirement(id = "R69-0-174")
    void needsOneToFiveRedirects() {
        assertThatThrownBy(() -> OAuthClient.redirectUrisOf(List.of())).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> OAuthClient.redirectUrisOf(Collections.nCopies(6, "https://example.com/cb")))
                .isInstanceOf(InvalidInputException.class);
        assertThat(OAuthClient.redirectUrisOf(Collections.nCopies(5, "https://example.com/cb")))
                .hasSize(5);
        assertThat(OAuthClient.redirectUrisOf(List.of("https://example.com/" + "a".repeat(1980))))
                .hasSize(1);
    }

    @Test
    void anUnnamedClientGetsAName() {
        assertThat(OAuthClient.nameOf(null)).isEqualTo(OAuthClient.UNNAMED);
        assertThat(OAuthClient.nameOf("  ")).isEqualTo(OAuthClient.UNNAMED);
        assertThat(OAuthClient.nameOf(" Claude Code ")).isEqualTo("Claude Code");
        assertThatThrownBy(() -> OAuthClient.nameOf("a".repeat(101))).isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-174")
    void redirectsOnlyToARegisteredUriExactly() {
        var client =
                new OAuthClient(new OAuthClientId("c"), "アプリ", List.of(URI.create("http://localhost:3000/cb")), null);

        assertThat(client.redirectsTo(URI.create("http://localhost:3000/cb"))).isTrue();
        assertThat(client.redirectsTo(URI.create("http://localhost:3000/cb/"))).isFalse();
    }

    @Test
    @Requirement(id = "R69-0-173")
    void aClientWithASecretIsAuthenticatedOnlyByThatSecret() {
        var secret = SecretToken.generate();
        var confidential = new OAuthClient(new OAuthClientId("c"), "アプリ", List.of(), secret.hash());
        var open = new OAuthClient(new OAuthClientId("p"), "アプリ", List.of(), null);

        assertThat(confidential.isAuthenticatedBy(secret.value())).isTrue();
        assertThat(confidential.isAuthenticatedBy(secret.value() + "x")).isFalse();
        assertThat(confidential.isAuthenticatedBy(null)).isFalse();
        assertThat(open.isAuthenticatedBy(null)).isTrue();
    }

    @Test
    void choosesTheAuthenticationFromTheRequestedMethod() {
        assertThat(OAuthClient.isConfidential(null)).isFalse();
        assertThat(OAuthClient.isConfidential("none")).isFalse();
        assertThat(OAuthClient.isConfidential("client_secret_post")).isTrue();
        assertThat(OAuthClient.isConfidential("client_secret_basic")).isTrue();
        assertThatThrownBy(() -> OAuthClient.isConfidential("private_key_jwt"))
                .isInstanceOf(InvalidInputException.class);
    }
}
