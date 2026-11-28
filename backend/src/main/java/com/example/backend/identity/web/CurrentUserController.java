package com.example.backend.identity.web;

import com.example.backend.identity.application.SignedInUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CurrentUserController {

    @GetMapping("/api/auth/me")
    CurrentUserResponse me(@AuthenticationPrincipal SignedInUser signedIn) {
        return CurrentUserResponse.of(signedIn.user());
    }
}
