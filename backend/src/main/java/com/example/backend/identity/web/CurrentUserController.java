package com.example.backend.identity.web;

import com.example.backend.identity.application.SignedInUser;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CurrentUserController {

    @GetMapping("/api/auth/me")
    ResponseEntity<CurrentUserResponse> me(@AuthenticationPrincipal @Nullable SignedInUser signedIn) {
        return signedIn == null
                ? ResponseEntity.noContent().build()
                : ResponseEntity.ok(CurrentUserResponse.of(signedIn.user()));
    }
}
