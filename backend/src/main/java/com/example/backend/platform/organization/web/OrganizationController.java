package com.example.backend.platform.organization.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.application.CustomerOrganizations;
import com.example.backend.platform.organization.application.OrganizationAdministration;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.organization.domain.OrganizationName;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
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
@RequestMapping("/api/organizations")
class OrganizationController {

    private final OrganizationAdministration administration;
    private final CustomerOrganizations customerOrganizations;

    OrganizationController(OrganizationAdministration administration, CustomerOrganizations customerOrganizations) {
        this.administration = administration;
        this.customerOrganizations = customerOrganizations;
    }

    @GetMapping("/mine")
    List<OrganizationResponse> mine(@AuthenticationPrincipal SignedInUser signedIn) {
        return customerOrganizations.mine(signedIn.user()).stream()
                .map(OrganizationResponse::of)
                .toList();
    }

    @PostMapping
    ResponseEntity<OrganizationResponse> create(
            @AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody NewOrganizationRequest request) {
        UUID company = request.companyId();
        OrganizationResponse created = OrganizationResponse.of(administration.create(
                new OrganizationName(request.name()),
                company == null ? null : new CustomerCompanyId(company),
                signedIn.user()));
        return ResponseEntity.created(URI.create("/api/organizations/" + created.id()))
                .body(created);
    }

    @PutMapping("/{id}")
    OrganizationResponse rename(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody OrganizationRequest request) {
        return OrganizationResponse.of(
                administration.rename(new OrganizationId(id), new OrganizationName(request.name()), signedIn.user()));
    }

    @PutMapping("/{id}/company")
    OrganizationResponse move(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody MoveRequest request) {
        return OrganizationResponse.of(administration.move(
                new OrganizationId(id), new CustomerCompanyId(request.companyId()), signedIn.user()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        administration.delete(new OrganizationId(id), signedIn.user());
    }

    @GetMapping("/{id}/members")
    List<MemberResponse> members(@PathVariable UUID id) {
        return administration.members(new OrganizationId(id)).stream()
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
        return MemberResponse.of(administration.addMember(new OrganizationId(id), email, signedIn.user()));
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id, @PathVariable UUID userId) {
        administration.removeMember(new OrganizationId(id), new UserId(userId), signedIn.user());
    }
}
