package com.example.backend.selfservice.announcement.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.selfservice.announcement.application.AnnouncementBoard;
import com.example.backend.selfservice.announcement.domain.Announcement;
import com.example.backend.selfservice.announcement.domain.AnnouncementDraft;
import com.example.backend.selfservice.announcement.domain.AnnouncementId;
import com.example.backend.selfservice.announcement.domain.ServiceCondition;
import com.example.backend.selfservice.announcement.domain.ServiceStatus;
import com.example.backend.selfservice.announcement.domain.StatusPage;
import com.example.backend.selfservice.announcement.domain.Tone;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AnnouncementController {

    record AnnouncementBody(
            @Nullable String itServiceKey,
            @NotNull String title,
            @NotNull String body,
            @NotNull Tone tone,
            @NotNull Instant startsAt,
            @Nullable Instant endsAt) {

        AnnouncementDraft toDraft() {
            return new AnnouncementDraft(
                    itServiceKey == null ? null : new ItServiceKey(itServiceKey), title, body, tone, startsAt, endsAt);
        }
    }

    record AnnouncementResponse(
            UUID id,
            @Nullable String itServiceKey,
            String title,
            String body,
            Tone tone,
            Instant startsAt,
            @Nullable Instant endsAt) {

        static AnnouncementResponse of(Announcement announcement) {
            AnnouncementDraft draft = announcement.draft();
            ItServiceKey itService = draft.itService();
            return new AnnouncementResponse(
                    announcement.id().value(),
                    itService == null ? null : itService.value(),
                    draft.title(),
                    draft.body(),
                    draft.tone(),
                    draft.startsAt(),
                    draft.endsAt());
        }
    }

    record ServiceStatusResponse(
            String itServiceKey,
            String itServiceName,
            ServiceCondition condition,
            List<AnnouncementResponse> current,
            List<AnnouncementResponse> upcoming) {

        static ServiceStatusResponse of(ServiceStatus status) {
            return new ServiceStatusResponse(
                    status.key().value(),
                    status.name(),
                    status.condition(),
                    status.current().stream().map(AnnouncementResponse::of).toList(),
                    status.upcoming().stream().map(AnnouncementResponse::of).toList());
        }
    }

    record StatusPageResponse(List<AnnouncementResponse> general, List<ServiceStatusResponse> services) {

        static StatusPageResponse of(StatusPage page) {
            return new StatusPageResponse(
                    page.general().stream().map(AnnouncementResponse::of).toList(),
                    page.services().stream().map(ServiceStatusResponse::of).toList());
        }
    }

    private final AnnouncementBoard board;

    AnnouncementController(AnnouncementBoard board) {
        this.board = board;
    }

    @GetMapping("/api/announcements")
    List<AnnouncementResponse> list() {
        return board.list().stream().map(AnnouncementResponse::of).toList();
    }

    @GetMapping("/api/announcements/current")
    List<AnnouncementResponse> current(
            @AuthenticationPrincipal SignedInUser signedIn,
            @RequestParam(required = false) @Nullable String itService) {
        return board.shownNow(signedIn.user(), itService == null ? null : new ItServiceKey(itService)).stream()
                .map(AnnouncementResponse::of)
                .toList();
    }

    @GetMapping("/api/service-status")
    StatusPageResponse status(@AuthenticationPrincipal SignedInUser signedIn) {
        return StatusPageResponse.of(board.statusPage(signedIn.user()));
    }

    @PostMapping("/api/announcements")
    @ResponseStatus(HttpStatus.CREATED)
    AnnouncementResponse create(
            @AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody AnnouncementBody body) {
        return AnnouncementResponse.of(board.create(body.toDraft(), signedIn.user()));
    }

    @PutMapping("/api/announcements/{id}")
    AnnouncementResponse change(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody AnnouncementBody body) {
        return AnnouncementResponse.of(board.change(new AnnouncementId(id), body.toDraft(), signedIn.user()));
    }

    @DeleteMapping("/api/announcements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        board.delete(new AnnouncementId(id), signedIn.user());
    }
}
