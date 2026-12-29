package com.stayinn.auth;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;

final class LinkToken {
    private static final SecureRandom RANDOM = new SecureRandom();

    private LinkToken() {}

    static String generate() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static byte[] digest(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }
}
