package com.example.backend.notification.infrastructure;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.notification.application.Outbox;
import com.example.backend.notification.domain.Mail;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Component;

@Component
class SmtpOutbox implements Outbox {

    private final MailSender sender;
    private final String from;

    SmtpOutbox(MailSender sender, @Value("${app.mail.from}") String from) {
        this.sender = sender;
        this.from = from;
    }

    @Override
    public void send(Mail mail) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(mail.to().value());
        EmailAddress replyTo = mail.replyTo();
        if (replyTo != null) {
            message.setReplyTo(replyTo.value());
        }
        message.setSubject(mail.subject());
        message.setText(mail.body());
        sender.send(message);
    }
}
