package com.example.backend.operator.web;

import com.example.backend.identity.domain.NewPassword;
import com.example.backend.operator.application.OperatorPasswords;
import com.example.backend.operator.application.SignedInOperator;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OperatorAccountController {

    record PasswordChangeBody(
            @NotNull String currentPassword, @NotNull String password) {}

    private final OperatorPasswords passwords;
    private final SecurityContextRepository sessionContexts = new HttpSessionSecurityContextRepository();

    OperatorAccountController(OperatorPasswords passwords) {
        this.passwords = passwords;
    }

    @GetMapping("/api/operator/auth/me")
    ResponseEntity<OperatorResponse> me(@AuthenticationPrincipal @Nullable SignedInOperator signedIn) {
        return signedIn == null
                ? ResponseEntity.noContent().build()
                : ResponseEntity.ok(OperatorResponse.of(signedIn.operator()));
    }

    @PutMapping("/api/operator/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(
            @Valid @RequestBody PasswordChangeBody body,
            @AuthenticationPrincipal SignedInOperator signedIn,
            HttpServletRequest request,
            HttpServletResponse response) {
        SignedInOperator changed = new SignedInOperator(
                passwords.change(signedIn.operator().id(), body.currentPassword(), new NewPassword(body.password())));
        changed.eraseCredentials();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(changed, null, changed.getAuthorities()));
        SecurityContextHolder.setContext(context);
        sessionContexts.saveContext(context, request, response);
    }
}
