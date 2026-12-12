package com.example.backend.configuration.contract.web;

import com.example.backend.configuration.contract.application.ContractBook;
import com.example.backend.configuration.contract.application.MyContracts;
import com.example.backend.configuration.contract.domain.Contract;
import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.configuration.contract.domain.ContractPeriod;
import com.example.backend.configuration.contract.domain.ContractPlan;
import com.example.backend.configuration.contract.domain.ContractTerms;
import com.example.backend.configuration.servicecatalog.domain.ServiceOffering;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ContractController {

    record PeriodBody(@NotNull LocalDate startsOn, @Nullable LocalDate endsOn) {

        ContractPeriod toPeriod() {
            return new ContractPeriod(startsOn, endsOn);
        }
    }

    record NewContractBody(
            @NotNull UUID serviceId,
            @Nullable UUID companyId,
            @Nullable UUID organizationId,
            @NotNull LocalDate startsOn,
            @Nullable LocalDate endsOn,
            @Nullable UUID planId,

            @Nullable @Size(max = ServiceOffering.MAX_OPTIONS)
            List<@NotNull UUID> optionIds) {}

    record TermsBody(
            @NotNull UUID planId,

            @NotNull @Size(max = ServiceOffering.MAX_OPTIONS)
            List<@NotNull UUID> optionIds) {

        ContractTerms toTerms() {
            return new ContractTerms(new ServicePlanId(planId), options(optionIds));
        }
    }

    record PlanRef(UUID id, String name, String description) {}

    record OptionRef(UUID id, String name, String description, boolean added) {}

    record ServiceRef(UUID id, String name) {}

    record PartyRef(CustomerScope.Kind kind, UUID id, String name) {}

    record ContractResponse(
            UUID id,
            ServiceRef service,
            PartyRef party,
            LocalDate startsOn,
            @Nullable LocalDate endsOn,
            PlanRef plan,
            List<OptionRef> options) {

        static ContractResponse of(Contract contract) {
            CustomerScope party = contract.party();
            ContractPlan plan = contract.plan();
            return new ContractResponse(
                    contract.id().value(),
                    new ServiceRef(contract.service().value(), contract.serviceName()),
                    new PartyRef(party.kind(), party.id(), party.name()),
                    contract.period().startsOn(),
                    contract.period().endsOn(),
                    new PlanRef(plan.id().value(), plan.name(), plan.description()),
                    contract.options().stream()
                            .map(option -> new OptionRef(
                                    option.id().value(), option.name(), option.description(), option.added()))
                            .toList());
        }
    }

    private final ContractBook book;
    private final MyContracts myContracts;

    ContractController(ContractBook book, MyContracts myContracts) {
        this.book = book;
        this.myContracts = myContracts;
    }

    @GetMapping("/api/contracts/mine")
    List<ContractResponse> mine(@AuthenticationPrincipal SignedInUser signedIn) {
        return myContracts.of(signedIn.user()).stream()
                .map(ContractResponse::of)
                .toList();
    }

    @GetMapping("/api/customer-companies/{id}/contracts")
    List<ContractResponse> ofCompany(@PathVariable UUID id) {
        return book.ofCompany(new CustomerCompanyId(id)).stream()
                .map(ContractResponse::of)
                .toList();
    }

    @GetMapping("/api/service-catalog/{id}/contracts")
    List<ContractResponse> ofService(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return book.ofService(new ItServiceId(id), signedIn.user()).stream()
                .map(ContractResponse::of)
                .toList();
    }

    record PartyResponse(CustomerScope.Kind kind, UUID id, String name) {}

    @GetMapping("/api/contract-parties")
    List<PartyResponse> parties(@AuthenticationPrincipal SignedInUser signedIn) {
        return book.parties(signedIn.user()).stream()
                .map(party -> new PartyResponse(party.kind(), party.id(), party.name()))
                .toList();
    }

    @PostMapping("/api/contracts")
    ResponseEntity<ContractResponse> create(
            @AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody NewContractBody body) {
        UUID company = body.companyId();
        UUID organization = body.organizationId();
        if ((company == null) == (organization == null)) {
            throw new InvalidInputException("a contract is with either a company or an organization");
        }
        ContractResponse created = ContractResponse.of(book.create(
                new ItServiceId(body.serviceId()),
                company != null ? CustomerScope.Kind.COMPANY : CustomerScope.Kind.ORGANIZATION,
                company != null ? company : organization,
                new ContractPeriod(body.startsOn(), body.endsOn()),
                body.planId() == null ? null : new ServicePlanId(body.planId()),
                options(body.optionIds() == null ? List.of() : body.optionIds()),
                signedIn.user()));
        return ResponseEntity.created(URI.create("/api/contracts/" + created.id()))
                .body(created);
    }

    @PutMapping("/api/contracts/{id}")
    ContractResponse change(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody PeriodBody body) {
        return ContractResponse.of(book.changePeriod(new ContractId(id), body.toPeriod(), signedIn.user()));
    }

    @PutMapping("/api/contracts/{id}/terms")
    ContractResponse changeTerms(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id, @Valid @RequestBody TermsBody body) {
        return ContractResponse.of(book.changeTerms(new ContractId(id), body.toTerms(), signedIn.user()));
    }

    private static Set<ServiceOptionId> options(List<UUID> ids) {
        return ids.stream().map(ServiceOptionId::new).collect(Collectors.toSet());
    }

    @DeleteMapping("/api/contracts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        book.delete(new ContractId(id), signedIn.user());
    }
}
