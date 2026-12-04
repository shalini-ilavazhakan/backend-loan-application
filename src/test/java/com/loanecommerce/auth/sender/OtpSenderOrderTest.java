package com.loanecommerce.auth.sender;

import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotationAwareOrderComparator;

import com.loanecommerce.auth.OtpChannel;
import com.loanecommerce.testsupport.TestProps;

/**
 * With SPRING_PROFILES_ACTIVE=local,sms both senders exist. Spring sorts the injected List<OtpSender> by @Order,
 * and OtpDelivery uses the first sender that supports the channel, so SMS must go to 2Factor, email to the log.
 */
class OtpSenderOrderTest {

    @Test
    void realSmsSenderWinsOverDevLogger_emailStillGoesToDevLogger() {
        SmsOtpSender sms = new SmsOtpSender(TestProps.defaults());
        DevOtpSender dev = new DevOtpSender();
        List<OtpSender> senders = new ArrayList<>(List.of(dev, sms));
        AnnotationAwareOrderComparator.sort(senders);

        assertSame(sms, first(senders, OtpChannel.SMS));
        assertSame(dev, first(senders, OtpChannel.EMAIL));
    }

    private static OtpSender first(List<OtpSender> senders, OtpChannel channel) {
        return senders.stream().filter(s -> s.supports(channel)).findFirst().orElseThrow();
    }
}
