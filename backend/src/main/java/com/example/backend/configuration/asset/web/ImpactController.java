package com.example.backend.configuration.asset.web;

import com.example.backend.configuration.asset.application.ImpactAnalysis;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.Impact;
import com.example.backend.configuration.asset.domain.ImpactedAsset;
import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ServiceTier;
import com.example.backend.platform.identity.application.SignedInUser;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ImpactController {

    record DependentAsset(UUID id, String name, String typeName, int distance) {

        static DependentAsset of(ImpactedAsset impacted) {
            return new DependentAsset(
                    impacted.asset().id().value(),
                    impacted.asset().name(),
                    impacted.asset().typeName(),
                    impacted.distance());
        }
    }

    record AffectedService(UUID id, String name, ServiceTier tier) {

        static AffectedService of(ItService service) {
            return new AffectedService(
                    service.id().value(),
                    service.draft().name(),
                    service.draft().tier());
        }
    }

    record ImpactResponse(List<DependentAsset> assets, boolean truncated, List<AffectedService> services) {

        static ImpactResponse of(Impact impact) {
            return new ImpactResponse(
                    impact.assets().stream().map(DependentAsset::of).toList(),
                    impact.truncated(),
                    impact.services().stream().map(AffectedService::of).toList());
        }
    }

    private final ImpactAnalysis analysis;

    ImpactController(ImpactAnalysis analysis) {
        this.analysis = analysis;
    }

    @GetMapping("/api/assets/{id}/impact")
    ImpactResponse impact(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return ImpactResponse.of(analysis.impactOf(signedIn.user(), new AssetId(id)));
    }
}
