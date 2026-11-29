package com.example.backend.identity.web;

import com.example.backend.identity.application.AccountSettings;
import com.example.backend.identity.application.SignedInUser;
import com.example.backend.identity.domain.NewPassword;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/account")
class AccountController {

    record NameBody(@NotNull String displayName) {}

    record PasswordChangeBody(
            @NotNull String currentPassword, @NotNull String password) {}

    private final AccountSettings settings;

    AccountController(AccountSettings settings) {
        this.settings = settings;
    }

    @PutMapping
    UserResponse rename(@Valid @RequestBody NameBody body, @AuthenticationPrincipal SignedInUser signedIn) {
        return UserResponse.of(settings.rename(signedIn.user(), body.displayName()));
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@Valid @RequestBody PasswordChangeBody body, @AuthenticationPrincipal SignedInUser signedIn) {
        settings.changePassword(signedIn.user(), body.currentPassword(), new NewPassword(body.password()));
    }
}
