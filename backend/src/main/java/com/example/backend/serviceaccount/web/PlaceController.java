package com.example.backend.serviceaccount.web;

import com.example.backend.identity.application.SignedInUser;
import com.example.backend.serviceaccount.application.ServiceAccountAdministration;
import com.example.backend.serviceaccount.domain.PlaceId;
import com.example.backend.serviceaccount.domain.PlaceKind;
import com.example.backend.serviceaccount.domain.UnitName;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;

abstract class PlaceController {

    private final ServiceAccountAdministration administration;
    private final PlaceKind kind;

    PlaceController(ServiceAccountAdministration administration, PlaceKind kind) {
        this.administration = administration;
        this.kind = kind;
    }

    @GetMapping
    List<PlaceResponse> list() {
        return administration.places(kind).stream().map(PlaceResponse::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PlaceResponse add(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody PlaceRequest request) {
        return PlaceResponse.of(administration.addPlace(kind, new UnitName(request.name()), signedIn.user()));
    }

    @PutMapping("/{id}")
    PlaceResponse rename(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody PlaceRequest request) {
        return PlaceResponse.of(
                administration.renamePlace(kind, new PlaceId(id), new UnitName(request.name()), signedIn.user()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        administration.deletePlace(kind, new PlaceId(id), signedIn.user());
    }
}
