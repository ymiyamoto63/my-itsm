package com.example.backend.servicedesk.sla.web;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.sla.application.PlanSlaBook;
import com.example.backend.servicedesk.sla.domain.PlanSla;
import com.example.backend.servicedesk.sla.domain.PlanSlaEntry;
import com.example.backend.servicedesk.sla.web.GoalsBody.Goal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PlanSlaController {

    record SettingsBody(boolean aroundTheClock, @NotNull List<@NotNull @Valid Goal> goals) {

        PlanSla toSettings() {
            return new PlanSla(aroundTheClock, GoalsBody.toGoals(goals));
        }
    }

    record EntryResponse(UUID planId, String planName, String serviceName, boolean aroundTheClock, List<Goal> goals) {

        static EntryResponse of(PlanSlaEntry entry) {
            return new EntryResponse(
                    entry.plan().value(),
                    entry.planName(),
                    entry.serviceName(),
                    entry.settings().aroundTheClock(),
                    GoalsBody.of(entry.settings().goals()));
        }
    }

    private final PlanSlaBook book;

    PlanSlaController(PlanSlaBook book) {
        this.book = book;
    }

    @GetMapping("/api/services/{key}/plan-slas")
    List<EntryResponse> list(@PathVariable String key) {
        return book.of(new ItServiceKey(key)).stream().map(EntryResponse::of).toList();
    }

    @PutMapping("/api/services/{key}/plan-slas/{planId}")
    EntryResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID planId,
            @Valid @RequestBody SettingsBody body) {
        return EntryResponse.of(
                book.update(new ItServiceKey(key), new ServicePlanId(planId), body.toSettings(), signedIn.user()));
    }
}
