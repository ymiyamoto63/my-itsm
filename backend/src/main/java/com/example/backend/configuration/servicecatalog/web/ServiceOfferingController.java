package com.example.backend.configuration.servicecatalog.web;

import com.example.backend.configuration.servicecatalog.application.ServiceOfferings;
import com.example.backend.configuration.servicecatalog.domain.ServiceOffering;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionDraft;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanDraft;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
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
class ServiceOfferingController {

    record PlanBody(
            @NotNull String name,
            @NotNull String description,

            @NotNull @Size(max = ServiceOffering.MAX_OPTIONS)
            List<@NotNull UUID> optionIds) {

        ServicePlanDraft toDraft() {
            return new ServicePlanDraft(
                    name,
                    description,
                    optionIds.stream().map(ServiceOptionId::new).collect(Collectors.toSet()));
        }
    }

    record OptionBody(@NotNull String name, @NotNull String description) {

        ServiceOptionDraft toDraft() {
            return new ServiceOptionDraft(name, description);
        }
    }

    record OrderBody(
            @NotNull @Size(max = ServiceOffering.MAX_PLANS) List<@NotNull UUID> planIds) {}

    record PlanResponse(UUID id, String name, String description, List<UUID> optionIds) {}

    record OptionResponse(UUID id, String name, String description) {}

    record OfferingResponse(List<PlanResponse> plans, List<OptionResponse> options) {

        static OfferingResponse of(ServiceOffering offering) {
            return new OfferingResponse(
                    offering.plans().stream()
                            .map(plan -> new PlanResponse(
                                    plan.id().value(),
                                    plan.draft().name(),
                                    plan.draft().description(),
                                    offering.options().stream()
                                            .filter(option ->
                                                    plan.draft().options().contains(option.id()))
                                            .map(option -> option.id().value())
                                            .toList()))
                            .toList(),
                    offering.options().stream()
                            .map(option -> new OptionResponse(
                                    option.id().value(),
                                    option.draft().name(),
                                    option.draft().description()))
                            .toList());
        }
    }

    private final ServiceOfferings offerings;

    ServiceOfferingController(ServiceOfferings offerings) {
        this.offerings = offerings;
    }

    record CatalogPlanResponse(UUID id, String name, String serviceName) {}

    @GetMapping("/api/service-plans")
    List<CatalogPlanResponse> plans() {
        return offerings.allPlans().stream()
                .map(plan -> new CatalogPlanResponse(plan.id().value(), plan.name(), plan.serviceName()))
                .toList();
    }

    @GetMapping("/api/service-catalog/{id}/offering")
    OfferingResponse offering(@PathVariable UUID id) {
        return OfferingResponse.of(offerings.of(new ItServiceId(id)));
    }

    @PostMapping("/api/service-catalog/{id}/plans")
    @ResponseStatus(HttpStatus.CREATED)
    OfferingResponse addPlan(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id, @Valid @RequestBody PlanBody body) {
        return OfferingResponse.of(offerings.addPlan(new ItServiceId(id), body.toDraft(), signedIn.user()));
    }

    @PutMapping("/api/service-plans/{id}")
    OfferingResponse changePlan(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id, @Valid @RequestBody PlanBody body) {
        return OfferingResponse.of(offerings.changePlan(new ServicePlanId(id), body.toDraft(), signedIn.user()));
    }

    @DeleteMapping("/api/service-plans/{id}")
    OfferingResponse deletePlan(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return OfferingResponse.of(offerings.deletePlan(new ServicePlanId(id), signedIn.user()));
    }

    @PutMapping("/api/service-catalog/{id}/plan-order")
    OfferingResponse reorderPlans(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id, @Valid @RequestBody OrderBody body) {
        return OfferingResponse.of(offerings.reorderPlans(
                new ItServiceId(id),
                body.planIds().stream().map(ServicePlanId::new).toList(),
                signedIn.user()));
    }

    @PostMapping("/api/service-catalog/{id}/options")
    @ResponseStatus(HttpStatus.CREATED)
    OfferingResponse addOption(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody OptionBody body) {
        return OfferingResponse.of(offerings.addOption(new ItServiceId(id), body.toDraft(), signedIn.user()));
    }

    @PutMapping("/api/service-options/{id}")
    OfferingResponse changeOption(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody OptionBody body) {
        return OfferingResponse.of(offerings.changeOption(new ServiceOptionId(id), body.toDraft(), signedIn.user()));
    }

    @DeleteMapping("/api/service-options/{id}")
    OfferingResponse deleteOption(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return OfferingResponse.of(offerings.deleteOption(new ServiceOptionId(id), signedIn.user()));
    }
}
