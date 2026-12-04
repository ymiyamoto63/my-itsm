package com.example.backend.platform.organization.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.organization.application.CustomerCompanyAdministration;
import com.example.backend.platform.organization.application.CustomerOrganizations;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerCompanyName;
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
@RequestMapping("/api/customer-companies")
class CustomerCompanyController {

    record MyCompanyResponse(UUID id, String name) {}

    private final CustomerCompanyAdministration administration;
    private final CustomerOrganizations customerOrganizations;

    CustomerCompanyController(
            CustomerCompanyAdministration administration, CustomerOrganizations customerOrganizations) {
        this.administration = administration;
        this.customerOrganizations = customerOrganizations;
    }

    @GetMapping("/mine")
    List<MyCompanyResponse> mine(@AuthenticationPrincipal SignedInUser signedIn) {
        return customerOrganizations.myCompanies(signedIn.user()).stream()
                .map(company -> new MyCompanyResponse(company.id().value(), company.name()))
                .toList();
    }

    @GetMapping
    List<CustomerCompanyResponse> list() {
        return administration.list().stream().map(CustomerCompanyResponse::of).toList();
    }

    @PostMapping
    ResponseEntity<CustomerCompanyResponse> create(
            @AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody CustomerCompanyRequest request) {
        CustomerCompanyResponse created = CustomerCompanyResponse.of(
                administration.create(new CustomerCompanyName(request.name()), signedIn.user()));
        return ResponseEntity.created(URI.create("/api/customer-companies/" + created.id()))
                .body(created);
    }

    @PutMapping("/{id}")
    CustomerCompanyResponse rename(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody CustomerCompanyRequest request) {
        return CustomerCompanyResponse.of(administration.rename(
                new CustomerCompanyId(id), new CustomerCompanyName(request.name()), signedIn.user()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        administration.delete(new CustomerCompanyId(id), signedIn.user());
    }
}
