package com.bridgelabz.nps_feedback_backend.util;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class LinkTokenGeneratorTest {

    private static final Pattern BASE62_22 = Pattern.compile("^[0-9A-Za-z]{22}$");

    private final LinkTokenGenerator generator = new LinkTokenGenerator();

    @Test
    void generateToken_returns22CharBase62String() {
        String token = generator.generateToken();

        assertThat(token).matches(BASE62_22);
    }

    @Test
    void generateToken_producesUniqueValuesAcrossBatch() {
        int sampleSize = 1000;
        Set<String> tokens = new HashSet<>(sampleSize);

        for (int i = 0; i < sampleSize; i++) {
            String token = generator.generateToken();
            assertThat(token).matches(BASE62_22);
            tokens.add(token);
        }

        assertThat(tokens).hasSize(sampleSize);
    }

    @Test
    void hashToken_returnsDeterministic64CharLowercaseHexSha256() {
        String token = generator.generateToken();

        String hash1 = generator.hashToken(token);
        String hash2 = generator.hashToken(token);

        assertThat(hash1).matches("^[0-9a-f]{64}$");
        assertThat(hash1).isEqualTo(hash2);
        assertThat(hash1).isNotEqualTo(token);
    }
}
