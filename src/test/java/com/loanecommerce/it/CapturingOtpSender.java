package com.loanecommerce.it;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.loanecommerce.auth.OtpChannel;
import com.loanecommerce.auth.sender.OtpSender;

/** "test" profile OtpSender: keeps the latest OTP per destination so integration tests can log in. */
@Component
@Profile("test")
public class CapturingOtpSender implements OtpSender {

    private final Map<String, String> latest = new ConcurrentHashMap<>();

    @Override
    public boolean supports(OtpChannel channel) {
        return true;
    }

    @Override
    public void send(OtpChannel channel, String destination, String otp) {
        latest.put(destination, otp);
    }

    public String latestFor(String destination) {
        return latest.get(destination);
    }

    public void clear() {
        latest.clear();
    }
}
