package com.example.backend.servicedesk.slagoal.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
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

    @GetMapping("/api/support-desks/{key}/sla-goals")
    SlaGoalsBody goals(@PathVariable String key) {
        return SlaGoalsBody.of(book.goals(new SupportDeskKey(key)));
    }

    @PutMapping("/api/support-desks/{key}/sla-goals")
    SlaGoalsBody updateGoals(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody SlaGoalsBody body) {
        return SlaGoalsBody.of(book.updateGoals(new SupportDeskKey(key), body.toGoals(), signedIn.user()));
    }

    @GetMapping("/api/support-desks/{key}/request-types/{typeId}/sla-goals")
    SlaGoalsBody typeGoals(@PathVariable String key, @PathVariable UUID typeId) {
        return SlaGoalsBody.of(book.typeGoals(new SupportDeskKey(key), new RequestTypeId(typeId)));
    }

    @PutMapping("/api/support-desks/{key}/request-types/{typeId}/sla-goals")
    SlaGoalsBody updateTypeGoals(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID typeId,
            @Valid @RequestBody SlaGoalsBody body) {
        return SlaGoalsBody.of(book.updateTypeGoals(
                new SupportDeskKey(key), new RequestTypeId(typeId), body.toGoals(), signedIn.user()));
    }
}
