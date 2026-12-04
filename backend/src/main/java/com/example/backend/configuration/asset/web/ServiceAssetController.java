package com.example.backend.configuration.asset.web;

import com.example.backend.configuration.asset.application.SupportingAssets;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.AssetRef;
import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceTier;
import com.example.backend.platform.identity.application.SignedInUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ServiceAssetController {

    record AssetsBody(@NotNull Set<UUID> assetIds) {}

    record SupportingAsset(UUID id, String name, String typeName) {

        static SupportingAsset of(AssetRef asset) {
            return new SupportingAsset(asset.id().value(), asset.name(), asset.typeName());
        }
    }

    record SupportedService(UUID id, String name, ServiceTier tier) {

        static SupportedService of(ItService service) {
            return new SupportedService(
                    service.id().value(),
                    service.draft().name(),
                    service.draft().tier());
        }
    }

    private final SupportingAssets supporting;

    ServiceAssetController(SupportingAssets supporting) {
        this.supporting = supporting;
    }

    @GetMapping("/api/services/{id}/assets")
    List<SupportingAsset> assetsOf(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return supporting.assetsOf(signedIn.user(), new ItServiceId(id)).stream()
                .map(SupportingAsset::of)
                .toList();
    }

    @PutMapping("/api/services/{id}/assets")
    List<SupportingAsset> link(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody AssetsBody body) {
        Set<AssetId> ids = body.assetIds().stream().map(AssetId::new).collect(Collectors.toSet());
        return supporting.link(signedIn.user(), new ItServiceId(id), ids).stream()
                .map(SupportingAsset::of)
                .toList();
    }

    @GetMapping("/api/assets/{id}/services")
    List<SupportedService> servicesOf(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return supporting.servicesOf(signedIn.user(), new AssetId(id)).stream()
                .map(SupportedService::of)
                .toList();
    }
}
