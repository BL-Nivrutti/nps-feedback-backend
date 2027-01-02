package com.bridgelabz.nps_feedback_backend.util;

import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.security.SecureRandom;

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
