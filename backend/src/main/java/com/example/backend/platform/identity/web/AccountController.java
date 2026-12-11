package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.AccountSettings;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.NewPassword;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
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
            @NotNull String currentPassword,
            @NotNull String password,
            @Nullable Boolean revokeApiTokens) {}

    private final AccountSettings settings;
    private final SecurityContextRepository sessionContexts = new HttpSessionSecurityContextRepository();

    AccountController(AccountSettings settings) {
        this.settings = settings;
    }

    @PutMapping
    UserResponse rename(@Valid @RequestBody NameBody body, @AuthenticationPrincipal SignedInUser signedIn) {
        return UserResponse.of(settings.rename(signedIn.user(), body.displayName()));
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(
            @Valid @RequestBody PasswordChangeBody body,
            @AuthenticationPrincipal SignedInUser signedIn,
            HttpServletRequest request,
            HttpServletResponse response) {
        SignedInUser changed = new SignedInUser(settings.changePassword(
                signedIn.user(),
                body.currentPassword(),
                new NewPassword(body.password()),
                Boolean.TRUE.equals(body.revokeApiTokens())));
        changed.eraseCredentials();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(changed, null, changed.getAuthorities()));
        sessionContexts.saveContext(context, request, response);
    }
}
