package com.example.backend.servicedesk.commentedit.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.commentedit.application.CommentEditing;
import com.example.backend.servicedesk.request.domain.ActivityId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CommentEditController {

    record EditBody(@NotNull String body) {}

    private final CommentEditing editing;

    CommentEditController(CommentEditing editing) {
        this.editing = editing;
    }

    @PutMapping("/api/requests/{key}/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void edit(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID id,
            @Valid @RequestBody EditBody body) {
        editing.edit(signedIn.user(), RequestKey.parse(key), new ActivityId(id), body.body());
    }

    @DeleteMapping("/api/requests/{key}/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        editing.delete(signedIn.user(), RequestKey.parse(key), new ActivityId(id));
    }
}
