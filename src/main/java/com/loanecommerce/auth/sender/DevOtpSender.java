package com.loanecommerce.auth.sender;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.loanecommerce.auth.OtpChannel;
import com.loanecommerce.common.util.EmailUtil;
import com.loanecommerce.common.util.PhoneUtil;

/**
 * Dev/local profiles only: prints the OTP to the server log instead of sending it. Never active in prod.
 * Ordered last, so a real sender (e.g. {@link SmsOtpSender} with the {@code sms} profile) wins for its channel.
 */
@Component
@Profile({"dev", "local"})
@Order(Ordered.LOWEST_PRECEDENCE)
public class DevOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(DevOtpSender.class);

    @Override
    public boolean supports(OtpChannel channel) {
        return true;
    }

    @Override
    public void send(OtpChannel channel, String destination, String otp) {
        String masked = channel == OtpChannel.EMAIL ? EmailUtil.mask(destination) : PhoneUtil.mask(destination);
        log.warn("[DEV ONLY] {} OTP for {} is {}", channel, masked, otp);
    }
}
