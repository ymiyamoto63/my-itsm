package com.example.backend.integration.intake.web;

import com.example.backend.integration.intake.application.MailIntake;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class InboundMailController {

    private final MailIntake intake;
    private final String trustedAuthservId;

    InboundMailController(MailIntake intake, @Value("${app.inbound-mail.authserv-id:}") String trustedAuthservId) {
        this.intake = intake;
        this.trustedAuthservId = trustedAuthservId;
    }

    @PostMapping(value = "/api/inbound-mail", consumes = "message/rfc822")
    MailOutcomeResponse receive(@RequestBody byte[] raw) {
        return MailOutcomeResponse.of(intake.receive(InboundMailParser.parse(raw, trustedAuthservId)));
    }
}
