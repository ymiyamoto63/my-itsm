package com.example.backend.itsm.change.web;

import com.example.backend.itsm.change.application.ChangeFreezeCalendar;
import com.example.backend.itsm.change.domain.ChangeFreeze;
import com.example.backend.itsm.change.domain.ChangeFreezeId;
import com.example.backend.platform.identity.application.SignedInUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/change-freezes")
class ChangeFreezeController {

    record FreezeResponse(UUID id, String name, Instant start, Instant end) {

        static FreezeResponse of(ChangeFreeze freeze) {
            return new FreezeResponse(freeze.id().value(), freeze.name(), freeze.start(), freeze.end());
        }
    }

    record FreezeBody(
            @NotNull String name,
            @NotNull Instant start,
            @NotNull Instant end) {}

    private final ChangeFreezeCalendar calendar;

    ChangeFreezeController(ChangeFreezeCalendar calendar) {
        this.calendar = calendar;
    }

    @GetMapping
    List<FreezeResponse> between(@RequestParam Instant from, @RequestParam Instant to) {
        return calendar.between(from, to).stream().map(FreezeResponse::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    FreezeResponse add(@Valid @RequestBody FreezeBody body, @AuthenticationPrincipal SignedInUser signedIn) {
        return FreezeResponse.of(calendar.add(body.name(), body.start(), body.end(), signedIn.user()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable UUID id, @AuthenticationPrincipal SignedInUser signedIn) {
        calendar.remove(new ChangeFreezeId(id), signedIn.user());
    }
}
