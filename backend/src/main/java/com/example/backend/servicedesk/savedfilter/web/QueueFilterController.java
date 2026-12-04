package com.example.backend.servicedesk.savedfilter.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.savedfilter.application.QueueFilters;
import com.example.backend.servicedesk.savedfilter.domain.SavedFilterId;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/queue/filters")
class QueueFilterController {

    private final QueueFilters filters;

    QueueFilterController(QueueFilters filters) {
        this.filters = filters;
    }

    @GetMapping
    List<SavedFilterResponse> list(@AuthenticationPrincipal SignedInUser signedIn) {
        return filters.list(signedIn.user()).stream()
                .map(filter -> SavedFilterResponse.of(filter, signedIn.user()))
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    SavedFilterResponse create(
            @AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody SavedFilterRequest request) {
        return SavedFilterResponse.of(filters.create(signedIn.user(), request.toDraft()), signedIn.user());
    }

    @PutMapping("/{id}")
    SavedFilterResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody SavedFilterRequest request) {
        return SavedFilterResponse.of(
                filters.update(signedIn.user(), new SavedFilterId(id), request.toDraft()), signedIn.user());
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        filters.delete(signedIn.user(), new SavedFilterId(id));
        return ResponseEntity.noContent().build();
    }
}
