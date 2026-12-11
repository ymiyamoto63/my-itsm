package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.request.application.ParticipantRoster;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ParticipantController {

    private final ParticipantRoster roster;

    ParticipantController(ParticipantRoster roster) {
        this.roster = roster;
    }

    @PostMapping("/api/requests/{key}/participants")
    List<ParticipantResponse> add(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody ParticipantRequest request) {
        return roster.add(signedIn.user(), RequestKey.parse(key), emailOf(request.email())).stream()
                .map(ParticipantResponse::of)
                .toList();
    }

    private static EmailAddress emailOf(String raw) {
        return EmailAddress.parse(raw).orElseThrow(() -> new InvalidInputException("not an email address: " + raw));
    }

    @DeleteMapping("/api/requests/{key}/participants/{userId}")
    List<ParticipantResponse> remove(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID userId) {
        return roster.remove(signedIn.user(), RequestKey.parse(key), new UserId(userId)).stream()
                .map(ParticipantResponse::of)
                .toList();
    }
}
