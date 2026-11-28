package com.loanecommerce.common.util;

import java.util.Locale;
import java.util.regex.Pattern;

import com.loanecommerce.common.exception.BadRequestException;

public final class EmailUtil {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private EmailUtil() {
    }

    /** Trims and lower-cases. Returns null for null/blank input. Throws BadRequestException if malformed. */
    public static String normalizeOptional(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String e = raw.trim().toLowerCase(Locale.ROOT);
        if (e.length() > 254 || !EMAIL.matcher(e).matches()) {
            throw new BadRequestException("INVALID_EMAIL", "Enter a valid email address");
        }
        return e;
    }

    public static String normalizeRequired(String raw) {
        String e = normalizeOptional(raw);
        if (e == null) {
            throw new BadRequestException("INVALID_EMAIL", "Email address is required");
        }
        return e;
    }

    /** e.g. "john.doe@example.com" -> "j***@example.com" */
    public static String mask(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        int at = email.indexOf('@');
        return email.charAt(0) + "***" + email.substring(at);
    }
}
