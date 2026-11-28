package com.loanecommerce.common.util;

import java.util.regex.Pattern;

import com.loanecommerce.common.exception.BadRequestException;

/** Indian mobile number validation and E.164 normalization (+91XXXXXXXXXX). */
public final class PhoneUtil {

    private static final Pattern TEN_DIGITS = Pattern.compile("^[6-9]\\d{9}$");

    private PhoneUtil() {
    }

    /**
     * Accepts "9876543210", "09876543210", "919876543210", "+919876543210" (spaces and dashes ignored).
     *
     * @return E.164 form, e.g. "+919876543210"
     * @throws BadRequestException if the value is not a valid Indian mobile number
     */
    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException("INVALID_MOBILE", "Mobile number is required");
        }
        String digits = raw.trim().replaceAll("[\\s-]", "");
        if (digits.startsWith("+91")) {
            digits = digits.substring(3);
        } else if (digits.startsWith("91") && digits.length() == 12) {
            digits = digits.substring(2);
        } else if (digits.startsWith("0") && digits.length() == 11) {
            digits = digits.substring(1);
        }
        if (!TEN_DIGITS.matcher(digits).matches()) {
            throw new BadRequestException("INVALID_MOBILE", digits + " is not a valid Indian mobile number");
        }
        return "+91" + digits;
    }

    public static boolean isValid(String raw) {
        try {
            normalize(raw);
            return true;
        } catch (BadRequestException e) {
            return false;
        }
    }

    /** Masks all but the last 3 digits for safe logging, e.g. "+91*******210". */
    public static String mask(String e164) {
        if (e164 == null || e164.length() < 6) {
            return "***";
        }
        return e164.substring(0, 3) + "*".repeat(e164.length() - 6) + e164.substring(e164.length() - 3);
    }
}
