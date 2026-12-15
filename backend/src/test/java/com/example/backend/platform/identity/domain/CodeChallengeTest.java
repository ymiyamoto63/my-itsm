package com.example.backend.platform.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.shared.domain.InvalidInputException;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CodeChallengeTest {

    private static final String VERIFIER = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";
    private static final String CHALLENGE = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM";

    @Test
    @Requirement(id = "R69-0-173")
    void isMetOnlyByTheVerifierItWasMadeFrom() {
        var challenge = CodeChallenge.of(CHALLENGE, "S256");

        assertThat(challenge.isMetBy(VERIFIER)).isTrue();
        assertThat(challenge.isMetBy(VERIFIER.replace('d', 'e'))).isFalse();
        assertThat(challenge.isMetBy("short")).isFalse();
        assertThat(challenge.isMetBy(CHALLENGE)).isFalse();
    }

    @Test
    @Requirement(id = "R69-0-174")
    void acceptsOnlyS256AndAWellFormedChallenge() {
        assertThatThrownBy(() -> CodeChallenge.of(VERIFIER, "plain")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new CodeChallenge(CHALLENGE + "A")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new CodeChallenge("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw+cM"))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-173")
    void aCodeIsRedeemableUntilItExpires() {
        Instant now = Instant.parse("2026-12-08T00:00:00Z");
        var client = new OAuthClientId("c");
        var redirect = URI.create("http://localhost/cb");
        var code = AuthorizationCode.issue(
                client, new UserId(UUID.randomUUID()), redirect, new CodeChallenge(CHALLENGE), now);

        assertThat(code.isRedeemableBy(client, redirect, VERIFIER, now.plusSeconds(299)))
                .isTrue();
        assertThat(code.isRedeemableBy(client, redirect, VERIFIER, now.plusSeconds(300)))
                .isFalse();
        assertThat(code.isRedeemableBy(new OAuthClientId("d"), redirect, VERIFIER, now))
                .isFalse();
        assertThat(code.isRedeemableBy(client, URI.create("http://localhost/other"), VERIFIER, now))
                .isFalse();
        assertThat(code.isRedeemableBy(client, redirect, VERIFIER + "x", now)).isFalse();
    }

    @Test
    void theAnswerKeepsTheClientsOwnQueryAndState() {
        var client = new OAuthClient(new OAuthClientId("c"), "アプリ", List.of(), null);
        var request = new AuthorizationRequest(
                client, URI.create("https://app.example/cb?x=1"), new CodeChallenge(CHALLENGE), "a b");

        assertThat(request.approvedWith(new SecretToken("abc")))
                .isEqualTo(URI.create("https://app.example/cb?x=1&code=abc&state=a+b"));
        assertThat(new AuthorizationRequest(
                                client, URI.create("https://app.example/cb"), new CodeChallenge(CHALLENGE), null)
                        .denied())
                .isEqualTo(URI.create("https://app.example/cb?error=access_denied"));
    }
}
