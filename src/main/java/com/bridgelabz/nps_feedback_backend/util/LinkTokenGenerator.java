package com.bridgelabz.nps_feedback_backend.util;

import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Generates opaque, URL-safe, 128-bit cryptographically random tokens encoded in base62
 * (fixed width of 22 characters). Contains no encoded database IDs or predictable data.
 */
@Component
public class LinkTokenGenerator {

    private static final int TOKEN_BYTES = 16; // 128 bits of entropy
    private static final int TOKEN_LENGTH = 22; // ceil(128 / log2(62)) = 22
    private static final char[] BASE62_ALPHABET =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz".toCharArray();
    private static final BigInteger BASE = BigInteger.valueOf(BASE62_ALPHABET.length);

    private final SecureRandom secureRandom;

    public LinkTokenGenerator() {
        this.secureRandom = new SecureRandom();
    }

    public String generateToken() {
        byte[] randomBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomBytes);
        return encodeBase62FixedWidth(randomBytes);
    }

    /**
     * Computes a lowercase 64-char SHA-256 hex digest for constant-length indexed token lookup (UC-04).
     */
    public String hashToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Token must not be blank");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }

    private String encodeBase62FixedWidth(byte[] bytes) {
        BigInteger value = new BigInteger(1, bytes);
        char[] chars = new char[TOKEN_LENGTH];
        for (int i = TOKEN_LENGTH - 1; i >= 0; i--) {
            BigInteger[] divRem = value.divideAndRemainder(BASE);
            chars[i] = BASE62_ALPHABET[divRem[1].intValue()];
            value = divRem[0];
        }
        return new String(chars);
    }
}
