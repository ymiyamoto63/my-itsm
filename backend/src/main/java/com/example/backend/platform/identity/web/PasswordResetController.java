package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.AttemptLimits;
import com.example.backend.platform.identity.application.PasswordSetup;
import com.example.backend.platform.identity.domain.AttemptKind;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PasswordResetController {

    record ResetBody(@NotNull String email) {}

    private final PasswordSetup setup;
    private final AttemptLimits limits;

    PasswordResetController(PasswordSetup setup, AttemptLimits limits) {
        this.setup = setup;
        this.limits = limits;
    }

    @PostMapping("/api/password-reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void request(@Valid @RequestBody ResetBody body, HttpServletRequest request) {
        EmailAddress email = EmailAddress.parse(body.email())
                .orElseThrow(() -> new InvalidInputException("the email is not an email address"));
        limits.admit(AttemptKind.PASSWORD_RESET, email.value(), request.getRemoteAddr());
        setup.requestReset(email);
    }
}
