package com.example.backend.platform.organization.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.organization.application.CustomerInvitations;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CustomerInvitationController {

    record InvitableResponse(UUID id, String name, @Nullable String companyName) {}

    record InvitationBody(@NotNull String email, @NotNull String displayName) {}

    record InvitedResponse(boolean invited) {}

    private final CustomerInvitations invitations;

    CustomerInvitationController(CustomerInvitations invitations) {
        this.invitations = invitations;
    }

    @GetMapping("/api/organizations/invitable")
    List<InvitableResponse> invitable(@AuthenticationPrincipal SignedInUser signedIn) {
        return invitations.invitable(signedIn.user()).stream()
                .map(invitable -> new InvitableResponse(
                        invitable.organization().id().value(),
                        invitable.organization().name(),
                        invitable.companyName()))
                .toList();
    }

    @PostMapping("/api/organizations/{id}/invitations")
    InvitedResponse invite(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody InvitationBody body) {
        EmailAddress email = EmailAddress.parse(body.email())
                .orElseThrow(() -> new InvalidInputException("the email is not an email address"));
        return new InvitedResponse(
                invitations.invite(signedIn.user(), new OrganizationId(id), email, body.displayName()));
    }
}
