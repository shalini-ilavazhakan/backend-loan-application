package com.loanecommerce.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.loanecommerce.testsupport.TestProps;

class OtpGeneratorAndHasherTest {

    private final OtpGenerator generator = new OtpGenerator(TestProps.defaults());
    private final OtpHasher hasher = new OtpHasher(TestProps.defaults());

    @Test
    void generatesSixDigitCodes_includingLeadingZeros() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            String otp = generator.generate();
            assertEquals(6, otp.length());
            assertTrue(otp.matches("\\d{6}"));
            seen.add(otp);
        }
        assertTrue(seen.size() > 1500, "codes should be well distributed");
    }

    @Test
    void hashIsDeterministic_andBoundToIdentifierAndOtp() {
        String h = hasher.hash("+919876543210", "123456");
        assertEquals(h, hasher.hash("+919876543210", "123456"));
        assertNotEquals(h, hasher.hash("+919876543211", "123456"));
        assertNotEquals(h, hasher.hash("+919876543210", "123457"));
        assertFalse(h.contains("123456"));
    }

    @Test
    void hashDependsOnServerSecret() {
        OtpHasher other = new OtpHasher(TestProps.withJwtSecret("another-secret-another-secret-123456789"));
        assertNotEquals(hasher.hash("x", "123456"), other.hash("x", "123456"));
    }

    @Test
    void matchesAcceptsOnlyTheRightOtp() {
        String h = hasher.hash("+919876543210", "123456");
        assertTrue(hasher.matches(h, "+919876543210", "123456"));
        assertFalse(hasher.matches(h, "+919876543210", "654321"));
        assertFalse(hasher.matches(h, "+919876543210", null));
        assertFalse(hasher.matches(null, "+919876543210", "123456"));
    }
}
