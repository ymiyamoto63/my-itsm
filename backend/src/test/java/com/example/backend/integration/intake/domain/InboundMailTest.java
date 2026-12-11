package com.example.backend.integration.intake.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class InboundMailTest {

    private static final ItServiceKey IT = new ItServiceKey("IT");

    @Test
    void findsTheRequestOfTheReceivingItServiceInTheSubject() {
        assertThat(mail("Re: [GA-3] [IT-12] PC が動かない", "").referencedRequestIn(IT))
                .contains(new RequestKey(IT, 12));
        assertThat(mail("Re: [GA-3] 椅子", "").referencedRequestIn(IT)).isEmpty();
        assertThat(mail("IT-12 PC が動かない", "").referencedRequestIn(IT)).isEmpty();
    }

    @Test
    void summaryIsTheSubjectCutToTheLimit() {
        assertThat(mail("  PC が動かない  ", "").summary()).isEqualTo("PC が動かない");
        assertThat(mail("   ", "").summary()).isEqualTo("(件名なし)");
        assertThat(mail("あ".repeat(255), "").summary()).hasSize(255);
        assertThat(mail("😀".repeat(300), "").summary()).isEqualTo("😀".repeat(255));
    }

    @Test
    void detailsAreTheWholeTextCutToTheLimit() {
        assertThat(mail("件名", "\n本文\n> 引用\n").details()).isEqualTo("本文\n> 引用");
        assertThat(mail("件名", "あ".repeat(10_001)).details()).isEqualTo("あ".repeat(10_000));
    }

    @Test
    void replyDropsTheQuotedMailAndTheLineIntroducingIt() {
        assertThat(mail("Re: [IT-1]", "まだ動きません\n\n2026/11/28 担当者 wrote:\n> 再起動してください\n")
                        .reply())
                .isEqualTo("まだ動きません");
        assertThat(mail("Re: [IT-1]", "まだ動きません\n担当者 さんが書きました：\n> 再起動\n").reply())
                .isEqualTo("まだ動きません");
        assertThat(mail("Re: [IT-1]", "まだ動きません\n> 再起動\n追伸").reply()).isEqualTo("まだ動きません");
    }

    @Test
    void replyKeepsTheWholeTextWhenNothingIsQuoted() {
        assertThat(mail("Re: [IT-1]", "試したこと:\n再起動\n").reply()).isEqualTo("試したこと:\n再起動");
        assertThat(mail("Re: [IT-1]", "次の手順:").reply()).isEqualTo("次の手順:");
        assertThat(mail("Re: [IT-1]", "> 引用だけ").reply()).isEmpty();
        assertThat(mail("Re: [IT-1]", "い".repeat(10_001)).reply()).isEqualTo("い".repeat(10_000));
    }

    @Test
    void keepsItsOwnCopyOfTheRecipients() {
        List<EmailAddress> recipients = new ArrayList<>(List.of(new EmailAddress("it@support.example")));
        InboundMail mail = new InboundMail(
                "<1@example>",
                new EmailAddress("alice@example.com"),
                "",
                recipients,
                "件名",
                "",
                false,
                false,
                List.of());

        recipients.clear();

        assertThat(mail.recipients()).containsExactly(new EmailAddress("it@support.example"));
    }

    @Test
    void namesTheSenderByThePersonalNameOrTheLocalPart() {
        assertThat(from(" Alice Smith ").senderDisplayName()).isEqualTo("Alice Smith");
        assertThat(from("  ").senderDisplayName()).isEqualTo("alice");
        assertThat(from("あ".repeat(101)).senderDisplayName()).isEqualTo("あ".repeat(100));
    }

    private static InboundMail from(String senderName) {
        return new InboundMail(
                "<1@example>",
                new EmailAddress("alice@example.com"),
                senderName,
                List.of(new EmailAddress("it@support.example")),
                "件名",
                "",
                false,
                false,
                List.of());
    }

    private static InboundMail mail(String subject, String text) {
        return new InboundMail(
                "<1@example>",
                new EmailAddress("alice@example.com"),
                "",
                List.of(new EmailAddress("it@support.example")),
                subject,
                text,
                false,
                false,
                List.of());
    }
}
