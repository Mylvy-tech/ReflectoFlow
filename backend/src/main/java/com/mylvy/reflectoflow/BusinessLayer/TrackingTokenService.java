package com.mylvy.reflectoflow.BusinessLayer;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.stereotype.Service;

// Makes the secret token of a tracking link, and its hash (AC 5).
// The token goes in the email link; only the hash goes in the database.
// If the database leaks, the hashes cannot be turned back into working links.
@Service
public class TrackingTokenService {

    private static final int TOKEN_BYTES = 32;   // 256 random bits: impossible to guess

    private final SecureRandom random = new SecureRandom();

    // 32 random bytes as Base64 URL-safe text without "=" padding: 43 characters of A-Z a-z 0-9 - _
    public String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // SHA-256 of the token text (UTF-8), written as 64 lowercase hex characters.
    // The Playwright helper (frontend/tests/shared/utils/database.ts) must hash the same way.
    public String hash(String token) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] digest = sha256.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // Every Java runtime must have SHA-256, so this cannot happen
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
