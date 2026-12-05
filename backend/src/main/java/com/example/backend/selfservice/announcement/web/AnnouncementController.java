package com.example.backend.selfservice.announcement.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.selfservice.announcement.application.AnnouncementBoard;
import com.example.backend.selfservice.announcement.domain.Announcement;
import com.example.backend.selfservice.announcement.domain.AnnouncementDraft;
import com.example.backend.selfservice.announcement.domain.AnnouncementId;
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
            @Nullable String supportDeskKey,
            @NotNull String title,
            @NotNull String body,
            @NotNull Tone tone,
            @NotNull Instant startsAt,
            @Nullable Instant endsAt) {

        AnnouncementDraft toDraft() {
            return new AnnouncementDraft(
                    supportDeskKey == null ? null : new SupportDeskKey(supportDeskKey),
                    title,
                    body,
                    tone,
                    startsAt,
                    endsAt);
        }
    }

    record AnnouncementResponse(
            UUID id,
            @Nullable String supportDeskKey,
            String title,
            String body,
            Tone tone,
            Instant startsAt,
            @Nullable Instant endsAt) {

        static AnnouncementResponse of(Announcement announcement) {
            AnnouncementDraft draft = announcement.draft();
            SupportDeskKey supportDesk = draft.supportDesk();
            return new AnnouncementResponse(
                    announcement.id().value(),
                    supportDesk == null ? null : supportDesk.value(),
                    draft.title(),
                    draft.body(),
                    draft.tone(),
                    draft.startsAt(),
                    draft.endsAt());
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
    List<AnnouncementResponse> current(@RequestParam(required = false) @Nullable String supportDesk) {
        return board.shownNow(supportDesk == null ? null : new SupportDeskKey(supportDesk)).stream()
                .map(AnnouncementResponse::of)
                .toList();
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
