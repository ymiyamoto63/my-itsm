package com.example.backend.notification.application;

import com.example.backend.notification.domain.Mail;

public interface Outbox {

    void send(Mail mail);
}
