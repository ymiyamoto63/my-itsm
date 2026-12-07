package com.example.backend.platform.identity.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.regex.Pattern;

public record CodeChallenge(String value) {

    public static final String METHOD = "S256";
    private static final Pattern CHALLENGE = Pattern.compile("[A-Za-z0-9_-]{43}");
    private static final Pattern VERIFIER = Pattern.compile("[A-Za-z0-9._~-]{43,128}");

    public CodeChallenge {
        if (!CHALLENGE.matcher(value).matches()) {
            throw new InvalidInputException("code_challenge must be the S256 hash of a code verifier");
        }
    }

    public static CodeChallenge of(String value, String method) {
        if (!METHOD.equals(method)) {
            throw new InvalidInputException("code_challenge_method must be " + METHOD);
        }
        return new CodeChallenge(value);
    }

    public boolean isMetBy(String verifier) {
        if (!VERIFIER.matcher(verifier).matches()) {
            return false;
        }
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return MessageDigest.isEqual(
                    Base64.getUrlEncoder().withoutPadding().encode(hash), value.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("every Java runtime provides SHA-256", e);
        }
    }
}
