package com.example.backend.integration.assistant.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

final class SnowflakeJwt {

    static final Duration LIFETIME = Duration.ofMinutes(59);

    private final String qualifiedUser;
    private final String fingerprint;
    private final PrivateKey privateKey;
    private final JsonMapper json;

    SnowflakeJwt(String account, String user, String pemPrivateKey, JsonMapper json) {
        this.qualifiedUser = account.toUpperCase(Locale.ROOT).replace('.', '-') + "." + user.toUpperCase(Locale.ROOT);
        this.json = json;
        try {
            this.privateKey =
                    KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der(pemPrivateKey)));
            this.fingerprint = "SHA256:"
                    + Base64.getEncoder()
                            .encodeToString(MessageDigest.getInstance("SHA-256")
                                    .digest(publicKeyOf(privateKey).getEncoded()));
        } catch (GeneralSecurityException | IllegalArgumentException invalid) {
            throw new IllegalStateException(
                    "app.assistant.snowflake.private-key is not an unencrypted PKCS#8 RSA key", invalid);
        }
    }

    String fingerprint() {
        return fingerprint;
    }

    String tokenAt(Instant now) {
        Map<String, Object> header = Map.of("alg", "RS256", "typ", "JWT");
        Map<String, Object> claims = Map.of(
                "iss",
                qualifiedUser + "." + fingerprint,
                "sub",
                qualifiedUser,
                "iat",
                now.getEpochSecond(),
                "exp",
                now.plus(LIFETIME).getEpochSecond());
        String unsigned = encode(json.writeValueAsBytes(header)) + "." + encode(json.writeValueAsBytes(claims));
        try {
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(privateKey);
            signature.update(unsigned.getBytes(StandardCharsets.US_ASCII));
            return unsigned + "." + encode(signature.sign());
        } catch (GeneralSecurityException failed) {
            throw new IllegalStateException("the Snowflake token could not be signed", failed);
        }
    }

    static PublicKey publicKeyOf(PrivateKey key) throws GeneralSecurityException {
        if (!(key instanceof RSAPrivateCrtKey rsa)) {
            throw new GeneralSecurityException("the key has no public exponent");
        }
        return KeyFactory.getInstance("RSA")
                .generatePublic(new RSAPublicKeySpec(rsa.getModulus(), rsa.getPublicExponent()));
    }

    private static byte[] der(String pem) {
        String body = pem.replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        return Base64.getDecoder().decode(body);
    }

    private static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
