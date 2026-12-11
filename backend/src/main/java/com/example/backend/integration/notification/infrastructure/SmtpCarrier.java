package com.example.backend.integration.notification.infrastructure;

import com.example.backend.integration.notification.application.MailCarrier;
import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.platform.branding.application.ServiceDeskBranding;
import com.example.backend.platform.identity.domain.EmailAddress;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Component;

@Component
class SmtpCarrier implements MailCarrier {

    private final MailSender sender;
    private final ServiceDeskBranding branding;
    private final InternetAddress from;

    SmtpCarrier(MailSender sender, ServiceDeskBranding branding, @Value("${app.mail.from}") String from)
            throws AddressException {
        this.sender = sender;
        this.branding = branding;
        this.from = new InternetAddress(from, true);
    }

    @Override
    public void carry(Mail mail) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(sender());
        message.setTo(mail.to().value());
        EmailAddress replyTo = mail.replyTo();
        if (replyTo != null) {
            message.setReplyTo(replyTo.value());
        }
        message.setSubject(mail.subject());
        message.setText(mail.body());
        sender.send(message);
    }

    private String sender() {
        return named(branding.current().name().value());
    }

    private String named(String name) {
        try {
            return new InternetAddress(from.getAddress(), name, StandardCharsets.UTF_8.name()).toString();
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
