package com.kidsklub.shared.id;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

/**
 * Time-ordered UUID v7 generator (RFC 9562 layout).
 */
public final class PublicIds {

    private static final SecureRandom RANDOM = new SecureRandom();

    private PublicIds() {}

    public static UUID newUuid() {
        long unixMillis = Instant.now().toEpochMilli();
        byte[] random = new byte[10];
        RANDOM.nextBytes(random);

        long randA = ((random[0] & 0xFFL) << 4) | ((random[1] & 0xFFL) >> 4);
        long randBHigh = ((random[1] & 0x0FL) << 28)
                | ((random[2] & 0xFFL) << 20)
                | ((random[3] & 0xFFL) << 12)
                | ((random[4] & 0xFFL) << 4)
                | ((random[5] & 0xFFL) >> 4);
        long randBLow = ((random[5] & 0x0FL) << 48)
                | ((random[6] & 0xFFL) << 40)
                | ((random[7] & 0xFFL) << 32)
                | ((random[8] & 0xFFL) << 24)
                | ((random[9] & 0xFFL) << 16);

        long msb = (unixMillis << 16) | (0x7L << 12) | (randA & 0xFFFL);
        long lsb = (0x2L << 62) | randBHigh | randBLow;
        return new UUID(msb, lsb);
    }

    public static boolean isValidUuidString(String value) {
        if (value == null || value.length() != 36) {
            return false;
        }
        try {
            UUID.fromString(value);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}