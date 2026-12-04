package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.servicedesk.request.application.ServiceLevels;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SlaController {

    private final ServiceLevels serviceLevels;

    SlaController(ServiceLevels serviceLevels) {
        this.serviceLevels = serviceLevels;
    }

    @GetMapping("/api/sla")
    List<SlaResponse> measure(@AuthenticationPrincipal SignedInUser signedIn, @RequestParam List<String> requests) {
        return serviceLevels
                .measure(
                        signedIn.user(),
                        requests.stream().map(RequestKey::parse).toList())
                .entrySet()
                .stream()
                .map(entry -> SlaResponse.of(entry.getKey(), entry.getValue()))
                .toList();
    }

    @GetMapping("/api/projects/{key}/sla-goals")
    SlaGoalsBody goals(@PathVariable String key) {
        return SlaGoalsBody.of(serviceLevels.goals(new ProjectKey(key)));
    }

    @PutMapping("/api/projects/{key}/sla-goals")
    SlaGoalsBody updateGoals(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody SlaGoalsBody body) {
        return SlaGoalsBody.of(serviceLevels.updateGoals(new ProjectKey(key), body.toGoals(), signedIn.user()));
    }

    @GetMapping("/api/projects/{key}/request-types/{typeId}/sla-goals")
    SlaGoalsBody typeGoals(@PathVariable String key, @PathVariable UUID typeId) {
        return SlaGoalsBody.of(serviceLevels.typeGoals(new ProjectKey(key), new RequestTypeId(typeId)));
    }

    @PutMapping("/api/projects/{key}/request-types/{typeId}/sla-goals")
    SlaGoalsBody updateTypeGoals(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID typeId,
            @Valid @RequestBody SlaGoalsBody body) {
        return SlaGoalsBody.of(serviceLevels.updateTypeGoals(
                new ProjectKey(key), new RequestTypeId(typeId), body.toGoals(), signedIn.user()));
    }
}
