package com.example.backend.itsm.requestannouncement.web;

import com.example.backend.itsm.requestannouncement.application.RequestAnnouncementDesk;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.selfservice.announcement.domain.Announcement;
import com.example.backend.selfservice.announcement.domain.AnnouncementDraft;
import com.example.backend.selfservice.announcement.domain.Tone;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RequestAnnouncementController {

    record Customer(
            @NotNull CustomerScope.Kind kind, @NotNull UUID id) {

        CustomerScopeId ref() {
            return new CustomerScopeId(kind, id);
        }
    }

    record AnnouncementBody(
            @NotNull String itServiceKey,
            @Nullable List<@NotNull @Valid Customer> customers,
            @NotNull String title,
            @NotNull String body,
            @NotNull Tone tone,
            @NotNull Instant startsAt,
            @Nullable Instant endsAt) {

        AnnouncementDraft toDraft() {
            return new AnnouncementDraft(
                    new ItServiceKey(itServiceKey),
                    customers == null
                            ? List.of()
                            : customers.stream().map(Customer::ref).toList(),
                    title,
                    body,
                    tone,
                    startsAt,
                    endsAt);
        }
    }

    record AnnouncementResponse(
            UUID id,
            @Nullable String itServiceKey,
            String title,
            Tone tone,
            Instant startsAt,
            @Nullable Instant endsAt,
            @Nullable Instant notifiedAt) {

        static AnnouncementResponse of(Announcement announcement) {
            ItServiceKey itService = announcement.draft().itService();
            return new AnnouncementResponse(
                    announcement.id().value(),
                    itService == null ? null : itService.value(),
                    announcement.draft().title(),
                    announcement.draft().tone(),
                    announcement.draft().startsAt(),
                    announcement.draft().endsAt(),
                    announcement.notifiedAt());
        }
    }

    private final RequestAnnouncementDesk desk;

    RequestAnnouncementController(RequestAnnouncementDesk desk) {
        this.desk = desk;
    }

    @GetMapping("/api/requests/{key}/announcements")
    List<AnnouncementResponse> of(@PathVariable String key) {
        return desk.of(RequestKey.parse(key)).stream()
                .map(AnnouncementResponse::of)
                .toList();
    }

    @PostMapping("/api/requests/{key}/announcements")
    @ResponseStatus(HttpStatus.CREATED)
    AnnouncementResponse announce(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody AnnouncementBody body) {
        return AnnouncementResponse.of(desk.announce(RequestKey.parse(key), body.toDraft(), signedIn.user()));
    }
}
