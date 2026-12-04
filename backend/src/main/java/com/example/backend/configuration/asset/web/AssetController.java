package com.example.backend.configuration.asset.web;

import com.example.backend.configuration.asset.application.AssetCatalog;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.AssetTypeId;
import com.example.backend.platform.identity.application.SignedInUser;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assets")
class AssetController {

    private final AssetCatalog catalog;

    AssetController(AssetCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    List<AssetResponse> search(
            @AuthenticationPrincipal SignedInUser signedIn,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) @Nullable UUID type) {
        return catalog.search(signedIn.user(), q, type == null ? null : new AssetTypeId(type)).stream()
                .map(AssetResponse::of)
                .toList();
    }

    @GetMapping("/{id}")
    AssetResponse get(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return AssetResponse.of(catalog.get(signedIn.user(), new AssetId(id)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AssetResponse create(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody AssetRequest request) {
        return AssetResponse.of(catalog.create(signedIn.user(), request.toDraft()));
    }

    @PutMapping("/{id}")
    AssetResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody AssetRequest request) {
        return AssetResponse.of(catalog.update(signedIn.user(), new AssetId(id), request.toDraft()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        catalog.delete(signedIn.user(), new AssetId(id));
    }
}
