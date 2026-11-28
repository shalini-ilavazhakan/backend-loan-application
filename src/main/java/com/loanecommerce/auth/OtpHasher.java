package com.loanecommerce.auth;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

import com.loanecommerce.common.config.AppProperties;

/**
 * Keyed hash (HMAC-SHA256) of identifier + OTP. A plain hash of a 6-digit code could be brute-forced offline
 * from a database leak; the server-side key prevents that.
 */
@Component
public class OtpHasher {

    private static final String ALGORITHM = "HmacSHA256";

    private final byte[] key;

    public OtpHasher(AppProperties props) {
        this.key = props.jwt().secret().getBytes(StandardCharsets.UTF_8);
    }

    public String hash(String identifier, String otp) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(key, ALGORITHM));
            byte[] out = mac.doFinal(("otp|" + identifier + "|" + otp).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Unable to hash OTP", e);
        }
    }

    /** Constant-time comparison. */
    public boolean matches(String expectedHash, String identifier, String otp) {
        if (expectedHash == null || otp == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.UTF_8),
                hash(identifier, otp).getBytes(StandardCharsets.UTF_8));
    }
}
