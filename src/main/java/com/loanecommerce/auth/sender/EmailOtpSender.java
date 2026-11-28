package com.loanecommerce.auth.sender;

import java.time.Duration;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.azure.communication.email.EmailClient;
import com.azure.communication.email.EmailClientBuilder;
import com.azure.communication.email.models.EmailMessage;
import com.azure.communication.email.models.EmailSendResult;
import com.azure.core.util.polling.SyncPoller;
import com.loanecommerce.auth.OtpChannel;
import com.loanecommerce.common.config.AppProperties;

/** Sends OTP emails through Azure Communication Services (prod profile). */
@Component
@Profile("prod")
public class EmailOtpSender implements OtpSender {

    private final AppProperties props;
    private volatile EmailClient client;

    public EmailOtpSender(AppProperties props) {
        this.props = props;
    }

    @Override
    public boolean supports(OtpChannel channel) {
        return channel == OtpChannel.EMAIL;
    }

    @Override
    public void send(OtpChannel channel, String destination, String otp) {
        EmailMessage message = new EmailMessage()
                .setSenderAddress(props.email().senderAddress())
                .setToRecipients(destination)
                .setSubject("Your login code")
                .setBodyPlainText("Your login code is " + otp + ". It is valid for " + props.otp().ttlMinutes()
                        + " minutes. Do not share it with anyone.");

        SyncPoller<EmailSendResult, EmailSendResult> poller = client().beginSend(message);
        poller.waitForCompletion(Duration.ofSeconds(30));
    }

    private EmailClient client() {
        if (client == null) {
            synchronized (this) {
                if (client == null) {
                    String cs = props.email().acsConnectionString();
                    if (cs == null || cs.isBlank()) {
                        throw new IllegalStateException("ACS_CONNECTION_STRING is not configured");
                    }
                    client = new EmailClientBuilder().connectionString(cs).buildClient();
                }
            }
        }
        return client;
    }
}
