package com.example.backend.notification.infrastructure;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.notification.application.Outbox;
import com.example.backend.notification.domain.Mail;
import com.example.backend.tenant.application.CurrentTenant;
import com.example.backend.tenant.application.Tenants;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Component;

@Component
class SmtpOutbox implements Outbox {

    private final MailSender sender;
    private final Tenants tenants;
    private final InternetAddress from;

    SmtpOutbox(MailSender sender, Tenants tenants, @Value("${app.mail.from}") String from) throws AddressException {
        this.sender = sender;
        this.tenants = tenants;
        this.from = new InternetAddress(from, true);
    }

    @Override
    public void send(Mail mail) {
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
        return CurrentTenant.get()
                .flatMap(tenants::find)
                .map(tenant -> named(tenant.name().value()))
                .orElseGet(from::toString);
    }

    private String named(String name) {
        try {
            return new InternetAddress(from.getAddress(), name, StandardCharsets.UTF_8.name()).toString();
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
