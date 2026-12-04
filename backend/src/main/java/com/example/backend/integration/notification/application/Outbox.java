package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.Mail;

public interface Outbox {

    void send(Mail mail);
}
