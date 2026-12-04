package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.PasswordSetup;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.shared.domain.InvalidInputException;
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

    PasswordResetController(PasswordSetup setup) {
        this.setup = setup;
    }

    @PostMapping("/api/password-reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void request(@Valid @RequestBody ResetBody body) {
        setup.requestReset(EmailAddress.parse(body.email())
                .orElseThrow(() -> new InvalidInputException("the email is not an email address")));
    }
}
