package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.application.UserAdministration;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
class UserAdministrationController {

    private final UserAdministration administration;

    UserAdministrationController(UserAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    List<AccountResponse> search(
            @RequestParam(defaultValue = "") String q, @RequestParam(required = false) @Nullable Role role) {
        return administration.search(q, role).stream().map(AccountResponse::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    InvitationResponse invite(@Valid @RequestBody InvitationBody body, @AuthenticationPrincipal SignedInUser signedIn) {
        EmailAddress email = EmailAddress.parse(body.email())
                .orElseThrow(() -> new InvalidInputException("the email is not an email address"));
        return InvitationResponse.of(administration.invite(email, body.displayName(), body.role(), signedIn.user()));
    }

    @PutMapping("/{id}")
    AccountResponse update(
            @PathVariable UUID id,
            @Valid @RequestBody UserUpdateBody body,
            @AuthenticationPrincipal SignedInUser signedIn) {
        return AccountResponse.of(
                administration.update(new UserId(id), body.displayName(), body.role(), body.active(), signedIn.user()));
    }

    @PostMapping("/{id}/invitation")
    InvitationResponse resendInvitation(@PathVariable UUID id, @AuthenticationPrincipal SignedInUser signedIn) {
        return InvitationResponse.of(administration.resendInvitation(new UserId(id), signedIn.user()));
    }
}
