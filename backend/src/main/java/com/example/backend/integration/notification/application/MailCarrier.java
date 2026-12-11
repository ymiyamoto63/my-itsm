package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.Mail;

public interface MailCarrier {

    void carry(Mail mail);
}
