package com.example.backend.request.web;

import com.example.backend.request.application.MailIntake;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class InboundMailController {

    private final MailIntake intake;

    InboundMailController(MailIntake intake) {
        this.intake = intake;
    }

    @PostMapping(value = "/api/inbound-mail", consumes = "message/rfc822")
    MailOutcomeResponse receive(@RequestBody byte[] raw) {
        return MailOutcomeResponse.of(intake.receive(InboundMailParser.parse(raw)));
    }
}
