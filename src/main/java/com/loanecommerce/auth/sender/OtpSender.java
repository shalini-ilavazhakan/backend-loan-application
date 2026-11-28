package com.loanecommerce.auth.sender;

import com.loanecommerce.auth.OtpChannel;

/** Delivers an OTP to a destination. Implementations are selected by Spring profile. */
public interface OtpSender {

    boolean supports(OtpChannel channel);

    /** @param destination E.164 mobile (SMS) or lower-case email address (EMAIL) */
    void send(OtpChannel channel, String destination, String otp);
}
