package com.example.backend.servicedesk.slagoal.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.slagoal.application.SlaGoalBook;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SlaGoalController {

    private final SlaGoalBook book;

    SlaGoalController(SlaGoalBook book) {
        this.book = book;
    }

    @GetMapping("/api/services/{key}/sla-goals")
    SlaGoalsBody goals(@PathVariable String key) {
        return SlaGoalsBody.of(book.goals(new ItServiceKey(key)));
    }

    @PutMapping("/api/services/{key}/sla-goals")
    SlaGoalsBody updateGoals(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody SlaGoalsBody body) {
        return SlaGoalsBody.of(book.updateGoals(new ItServiceKey(key), body.toGoals(), signedIn.user()));
    }

    @GetMapping("/api/services/{key}/request-types/{typeId}/sla-goals")
    SlaGoalsBody typeGoals(@PathVariable String key, @PathVariable UUID typeId) {
        return SlaGoalsBody.of(book.typeGoals(new ItServiceKey(key), new RequestTypeId(typeId)));
    }

    @PutMapping("/api/services/{key}/request-types/{typeId}/sla-goals")
    SlaGoalsBody updateTypeGoals(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID typeId,
            @Valid @RequestBody SlaGoalsBody body) {
        return SlaGoalsBody.of(book.updateTypeGoals(
                new ItServiceKey(key), new RequestTypeId(typeId), body.toGoals(), signedIn.user()));
    }
}
