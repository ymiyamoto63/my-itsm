package com.example.backend.serviceaccount.web;

import com.example.backend.identity.application.SignedInUser;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.UserId;
import com.example.backend.serviceaccount.application.ServiceAccountAdministration;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.serviceaccount.domain.PlaceId;
import com.example.backend.serviceaccount.domain.ServiceAccount;
import com.example.backend.serviceaccount.domain.UnitName;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.tenant.domain.ServiceAccountId;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/service-accounts")
class ServiceAccountController {

    private final ServiceAccountAdministration administration;
    private final ServiceAccountSelection selection;

    ServiceAccountController(ServiceAccountAdministration administration, ServiceAccountSelection selection) {
        this.administration = administration;
        this.selection = selection;
    }

    @GetMapping("/mine")
    SelectionResponse mine(@AuthenticationPrincipal SignedInUser signedIn, HttpSession session) {
        return SelectionResponse.of(
                selection.choicesFor(signedIn.user()),
                selection.choose(signedIn.user(), chosen(session)).map(ServiceAccount::id));
    }

    @PutMapping("/selection")
    SelectionResponse choose(
            @AuthenticationPrincipal SignedInUser signedIn,
            HttpSession session,
            @RequestBody SelectionRequest request) {
        Optional<ServiceAccount> chosen = selection.choose(
                signedIn.user(), Optional.ofNullable(request.serviceAccountId()).map(ServiceAccountId::new));
        if (chosen.isPresent()) {
            session.setAttribute(ServiceAccountScopeFilter.CHOSEN, chosen.get().id());
        } else {
            session.removeAttribute(ServiceAccountScopeFilter.CHOSEN);
        }
        return SelectionResponse.of(selection.choicesFor(signedIn.user()), chosen.map(ServiceAccount::id));
    }

    @GetMapping
    List<ServiceAccountResponse> list() {
        return administration.list().stream().map(ServiceAccountResponse::of).toList();
    }

    @PostMapping
    ResponseEntity<ServiceAccountResponse> create(
            @AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody ServiceAccountRequest request) {
        ServiceAccountResponse created = ServiceAccountResponse.of(administration.create(
                new UnitName(request.name()), place(request.siteId()), place(request.departmentId()), signedIn.user()));
        return ResponseEntity.created(URI.create("/api/service-accounts/" + created.id()))
                .body(created);
    }

    @PutMapping("/{id}")
    ServiceAccountResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody ServiceAccountRequest request) {
        return ServiceAccountResponse.of(administration.update(
                new ServiceAccountId(id),
                new UnitName(request.name()),
                place(request.siteId()),
                place(request.departmentId()),
                signedIn.user()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        administration.delete(new ServiceAccountId(id), signedIn.user());
    }

    @GetMapping("/{id}/members")
    List<MemberResponse> members(@PathVariable UUID id) {
        return administration.members(new ServiceAccountId(id)).stream()
                .map(MemberResponse::of)
                .toList();
    }

    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    MemberResponse addMember(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody MemberRequest request) {
        EmailAddress email = EmailAddress.parse(request.email())
                .orElseThrow(() -> new InvalidInputException("the email is not an email address"));
        return MemberResponse.of(administration.addMember(new ServiceAccountId(id), email, signedIn.user()));
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id, @PathVariable UUID userId) {
        administration.removeMember(new ServiceAccountId(id), new UserId(userId), signedIn.user());
    }

    private static Optional<ServiceAccountId> chosen(HttpSession session) {
        return Optional.ofNullable(session.getAttribute(ServiceAccountScopeFilter.CHOSEN))
                .filter(ServiceAccountId.class::isInstance)
                .map(ServiceAccountId.class::cast);
    }

    private static Optional<PlaceId> place(@Nullable UUID id) {
        return Optional.ofNullable(id).map(PlaceId::new);
    }
}
