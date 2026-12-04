package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.PasswordSetup;
import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.domain.NewPassword;
import com.example.backend.platform.identity.domain.SecretToken;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/account-setup/{token}")
class PasswordSetupController {

    record SetupResponse(String email, String displayName) {}

    private final PasswordSetup setup;

    PasswordSetupController(PasswordSetup setup) {
        this.setup = setup;
    }

    @GetMapping
    SetupResponse find(@PathVariable String token) {
        UserAccount account = setup.find(new SecretToken(token));
        return new SetupResponse(account.user().email().value(), account.user().displayName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void complete(@PathVariable String token, @Valid @RequestBody PasswordBody body) {
        setup.complete(new SecretToken(token), new NewPassword(body.password()));
    }
}
