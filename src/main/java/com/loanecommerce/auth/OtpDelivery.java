package com.loanecommerce.auth;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.loanecommerce.auth.sender.OtpSender;

/**
 * Sends OTPs off the request thread, so the API response time is the same whether or not the account exists.
 * Failures are logged (class only, never the OTP or destination) and never surfaced to the caller.
 */
@Component
public class OtpDelivery {

    private static final Logger log = LoggerFactory.getLogger(OtpDelivery.class);

    private final List<OtpSender> senders;

    public OtpDelivery(List<OtpSender> senders) {
        this.senders = senders;
    }

    @Async("otpExecutor")
    public void dispatch(OtpChannel channel, String destination, String otp) {
        try {
            OtpSender sender = senders.stream()
                    .filter(s -> s.supports(channel))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("No OtpSender configured for " + channel));
            sender.send(channel, destination, otp);
        } catch (Exception e) {
            log.error("OTP delivery failed via {} ({})", channel, e.getClass().getSimpleName());
        }
    }
}
