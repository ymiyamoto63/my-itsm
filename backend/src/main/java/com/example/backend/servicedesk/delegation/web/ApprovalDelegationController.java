package com.example.backend.servicedesk.delegation.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.servicedesk.delegation.application.AbsenceDelegation;
import com.example.backend.servicedesk.delegation.domain.ApprovalDelegation;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/account/approval-delegate")
class ApprovalDelegationController {

    record DelegateBody(@NotNull String email) {}

    record DelegateResponse(UUID id, String displayName) {}

    record DelegationResponse(@Nullable DelegateResponse delegate) {

        static DelegationResponse of(@Nullable ApprovalDelegation delegation) {
            return new DelegationResponse(
                    delegation == null
                            ? null
                            : new DelegateResponse(
                                    delegation.delegate().id().value(),
                                    delegation.delegate().displayName()));
        }
    }

    private final AbsenceDelegation delegation;

    ApprovalDelegationController(AbsenceDelegation delegation) {
        this.delegation = delegation;
    }

    @GetMapping
    DelegationResponse current(@AuthenticationPrincipal SignedInUser signedIn) {
        return DelegationResponse.of(delegation.current(signedIn.user()).orElse(null));
    }

    @PutMapping
    DelegationResponse delegate(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody DelegateBody body) {
        EmailAddress email = EmailAddress.parse(body.email())
                .orElseThrow(() -> new InvalidInputException("not an email address: " + body.email()));
        return DelegationResponse.of(delegation.delegate(signedIn.user(), email));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clear(@AuthenticationPrincipal SignedInUser signedIn) {
        delegation.clear(signedIn.user());
    }
}
