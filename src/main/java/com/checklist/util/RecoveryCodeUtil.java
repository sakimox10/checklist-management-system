package com.checklist.util;

import java.security.SecureRandom;

public final class RecoveryCodeUtil {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

    private RecoveryCodeUtil() {}

    public static String generate() {
        // format: XXXX-XXXX-XXXX (12 chars, easy to read)
        StringBuilder sb = new StringBuilder(14);
        for (int i = 0; i < 12; i++) {
            if (i > 0 && i % 4 == 0) sb.append('-');
            sb.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
        }
        return sb.toString();
    }

    public static String normalize(String code) {
        if (code == null) return "";
        // accept "abcd-efgh-jkmn", "ABCDEFGHJKMN" or "abcd efgh jkmn" alike
        return code.toUpperCase().replaceAll("[^A-Z0-9]", "");
    }
}
