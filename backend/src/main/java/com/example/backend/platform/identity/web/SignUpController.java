package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.AttemptLimits;
import com.example.backend.platform.identity.application.CustomerSignUp;
import com.example.backend.platform.identity.application.SignUpSettings;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.AttemptKind;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SignUpController {

    record SignUpPolicy(boolean open) {}

    record SignUpBody(@NotNull String email, @NotNull String displayName) {}

    private final CustomerSignUp signUp;
    private final SignUpSettings settings;
    private final AttemptLimits limits;

    SignUpController(CustomerSignUp signUp, SignUpSettings settings, AttemptLimits limits) {
        this.signUp = signUp;
        this.settings = settings;
        this.limits = limits;
    }

    @GetMapping("/api/sign-up")
    SignUpPolicy policy() {
        return new SignUpPolicy(signUp.isOpen());
    }

    @PostMapping("/api/sign-up")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void signUp(@Valid @RequestBody SignUpBody body, HttpServletRequest request) {
        EmailAddress email = EmailAddress.parse(body.email())
                .orElseThrow(() -> new InvalidInputException("the email is not an email address"));
        limits.admit(AttemptKind.SIGN_UP, email.value(), request.getRemoteAddr());
        signUp.signUp(email, body.displayName());
    }

    @PutMapping("/api/settings/sign-up")
    SignUpPolicy setPolicy(@AuthenticationPrincipal SignedInUser signedIn, @RequestBody SignUpPolicy body) {
        settings.set(body.open(), signedIn.user());
        return body;
    }
}
