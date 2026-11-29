package com.example.backend.asset.web;

import com.example.backend.asset.application.AssetCatalog;
import com.example.backend.asset.domain.AssetId;
import com.example.backend.asset.domain.AssetTypeId;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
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
            @RequestParam(defaultValue = "") String q, @RequestParam(required = false) @Nullable UUID type) {
        return catalog.search(q, type == null ? null : new AssetTypeId(type)).stream()
                .map(AssetResponse::of)
                .toList();
    }

    @GetMapping("/{id}")
    AssetResponse get(@PathVariable UUID id) {
        return AssetResponse.of(catalog.get(new AssetId(id)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AssetResponse create(@Valid @RequestBody AssetRequest request) {
        return AssetResponse.of(catalog.create(request.toDraft()));
    }

    @PutMapping("/{id}")
    AssetResponse update(@PathVariable UUID id, @Valid @RequestBody AssetRequest request) {
        return AssetResponse.of(catalog.update(new AssetId(id), request.toDraft()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        catalog.delete(new AssetId(id));
    }
}
