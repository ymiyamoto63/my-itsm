package com.example.backend.integration.intake.web;

import com.example.backend.integration.intake.application.MailIntake;
import com.example.backend.integration.intake.domain.InboundMail;
import com.example.backend.platform.identity.application.AttemptLimits;
import com.example.backend.platform.identity.domain.AttemptKind;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class InboundMailController {

    private final MailIntake intake;
    private final String trustedAuthservId;
    private final AttemptLimits limits;

    InboundMailController(
            MailIntake intake,
            @Value("${app.inbound-mail.authserv-id:}") String trustedAuthservId,
            AttemptLimits limits) {
        this.intake = intake;
        this.trustedAuthservId = trustedAuthservId;
        this.limits = limits;
    }

    @PostMapping(value = "/api/inbound-mail", consumes = "message/rfc822")
    MailOutcomeResponse receive(@RequestBody byte[] raw, HttpServletRequest request) {
        InboundMail mail = InboundMailParser.parse(raw, trustedAuthservId);
        limits.admit(AttemptKind.MAIL_INTAKE, mail.from().value(), request.getRemoteAddr());
        return MailOutcomeResponse.of(intake.receive(mail));
    }
}
