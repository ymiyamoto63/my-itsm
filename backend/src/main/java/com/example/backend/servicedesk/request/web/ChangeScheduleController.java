package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.request.application.RequestDesk;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ChangeScheduleController {

    private final RequestDesk desk;

    ChangeScheduleController(RequestDesk desk) {
        this.desk = desk;
    }

    @PutMapping("/api/requests/{key}/change-plan")
    RequestResponse plan(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody ChangePlanRequest request) {
        return RequestResponse.of(
                desk.planChange(signedIn.user(), RequestKey.parse(key), request.plan()), signedIn.user());
    }

    @GetMapping("/api/changes")
    List<ScheduledChangeResponse> schedule(
            @AuthenticationPrincipal SignedInUser signedIn, @RequestParam Instant from, @RequestParam Instant to) {
        return desk.changeSchedule(signedIn.user(), from, to).stream()
                .map(change -> ScheduledChangeResponse.of(change, signedIn.user()))
                .toList();
    }
}
