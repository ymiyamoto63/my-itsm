package com.example.backend.configuration.asset.web;

import com.example.backend.configuration.asset.application.AssetCatalog;
import com.example.backend.configuration.asset.application.AssetTypeAdministration;
import com.example.backend.configuration.asset.domain.AssetTypeId;
import com.example.backend.platform.identity.application.SignedInUser;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/asset-types")
class AssetTypeController {

    private final AssetCatalog catalog;
    private final AssetTypeAdministration administration;

    AssetTypeController(AssetCatalog catalog, AssetTypeAdministration administration) {
        this.catalog = catalog;
        this.administration = administration;
    }

    @GetMapping
    List<AssetTypeResponse> list() {
        return catalog.types().stream().map(AssetTypeResponse::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AssetTypeResponse create(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody AssetTypeBody body) {
        return AssetTypeResponse.of(administration.create(body.toDraft(), signedIn.user()));
    }

    @PutMapping("/{id}")
    AssetTypeResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody AssetTypeBody body) {
        return AssetTypeResponse.of(administration.update(new AssetTypeId(id), body.toDraft(), signedIn.user()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        administration.delete(new AssetTypeId(id), signedIn.user());
    }
}
