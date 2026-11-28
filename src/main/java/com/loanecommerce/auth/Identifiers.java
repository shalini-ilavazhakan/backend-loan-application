package com.loanecommerce.auth;

import com.loanecommerce.common.util.EmailUtil;
import com.loanecommerce.common.util.PhoneUtil;

/** Normalizes login identifiers: E.164 mobile for SMS, lower-case email for EMAIL. */
final class Identifiers {

    private Identifiers() {
    }

    static OtpChannel detectChannel(String raw) {
        return raw != null && raw.contains("@") ? OtpChannel.EMAIL : OtpChannel.SMS;
    }

    static String normalize(String raw, OtpChannel channel) {
        return channel == OtpChannel.EMAIL ? EmailUtil.normalizeRequired(raw) : PhoneUtil.normalize(raw);
    }

    static String mask(String normalized, OtpChannel channel) {
        return channel == OtpChannel.EMAIL ? EmailUtil.mask(normalized) : PhoneUtil.mask(normalized);
    }
}
