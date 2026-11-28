package com.loanecommerce.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.loanecommerce.common.exception.BadRequestException;

class PhoneUtilTest {

    @ParameterizedTest
    @ValueSource(strings = { "9876543210", "09876543210", "919876543210", "+919876543210", "+91 98765-43210" })
    void normalizesValidFormatsToE164(String input) {
        assertEquals("+919876543210", PhoneUtil.normalize(input));
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "   ", "12345", "5876543210", "98765432101", "+14155550123", "abcdefghij" })
    void rejectsInvalidNumbers(String input) {
        assertThrows(BadRequestException.class, () -> PhoneUtil.normalize(input));
        assertFalse(PhoneUtil.isValid(input));
    }

    @Test
    void rejectsNull() {
        assertThrows(BadRequestException.class, () -> PhoneUtil.normalize(null));
    }

    @Test
    void isValidAcceptsGoodNumber() {
        assertTrue(PhoneUtil.isValid("9876543210"));
    }

    @Test
    void masksAllButLastThreeDigits() {
        assertEquals("+91*******210", PhoneUtil.mask("+919876543210"));
    }
}
