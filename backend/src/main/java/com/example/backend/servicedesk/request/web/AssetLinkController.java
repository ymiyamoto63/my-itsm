package com.example.backend.servicedesk.request.web;

import com.example.backend.configuration.asset.domain.Asset;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.request.application.AssetLinks;
import com.example.backend.servicedesk.request.application.RequestPortal;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AssetLinkController {

    private final RequestResponses responses;
    private final AssetLinks links;
    private final RequestPortal portal;

    AssetLinkController(AssetLinks links, RequestPortal portal, RequestResponses responses) {
        this.responses = responses;
        this.links = links;
        this.portal = portal;
    }

    @GetMapping("/api/requests/{key}/assets")
    List<LinkedAssetResponse> assets(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        RequestKey requestKey = RequestKey.parse(key);
        List<Asset> assets = signedIn.user().role().isStaff()
                ? links.assetsOf(signedIn.user(), requestKey)
                : portal.assetsOf(signedIn.user(), requestKey);
        return assets.stream().map(LinkedAssetResponse::of).toList();
    }

    @PutMapping("/api/requests/{key}/assets")
    List<LinkedAssetResponse> link(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody AssetLinksRequest request) {
        return links.link(signedIn.user(), RequestKey.parse(key), request.ids()).stream()
                .map(LinkedAssetResponse::of)
                .toList();
    }

    @GetMapping("/api/assets/{id}/requests")
    List<RequestResponse> requests(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return responses.list(links.requestsUsing(signedIn.user(), new AssetId(id)), signedIn.user());
    }
}
