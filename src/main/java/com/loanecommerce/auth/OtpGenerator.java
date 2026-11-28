package com.loanecommerce.auth;

import java.security.SecureRandom;

import org.springframework.stereotype.Component;

import com.loanecommerce.common.config.AppProperties;

@Component
public class OtpGenerator {

    private final SecureRandom random = new SecureRandom();
    private final int length;

    public OtpGenerator(AppProperties props) {
        this.length = props.otp().length();
    }

    /** Zero-padded numeric OTP, e.g. "042917". */
    public String generate() {
        int bound = (int) Math.pow(10, length);
        return String.format("%0" + length + "d", random.nextInt(bound));
    }
}
