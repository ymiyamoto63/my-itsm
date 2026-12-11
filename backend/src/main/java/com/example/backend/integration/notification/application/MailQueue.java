package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.integration.notification.domain.QueuedMail;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface MailQueue {

    QueuedMail add(Mail mail, Instant retryAt);

    List<QueuedMail> claimDue(Instant now, Instant claimedUntil, int limit);

    void remove(UUID id);

    void retryLater(QueuedMail mail, Instant retryAt);

    void giveUp(QueuedMail mail, Instant at);

    void forgetGivenUpBefore(Instant cutoff);
}
