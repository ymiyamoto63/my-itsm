package com.example.backend.configuration.asset.web;

import com.example.backend.configuration.asset.application.CustomerAssets;
import com.example.backend.configuration.asset.domain.Asset;
import com.example.backend.configuration.asset.domain.AssetAttribute;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.organization.domain.CustomerScope;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MyAssetController {

    record MyAssetResponse(
            UUID id,
            String typeName,
            String name,
            @Nullable CustomerScope customer,
            @Nullable String userName,
            List<AssetAttribute> attributes) {

        static MyAssetResponse of(Asset asset) {
            return new MyAssetResponse(
                    asset.id().value(),
                    asset.typeName(),
                    asset.name(),
                    asset.customer(),
                    asset.owner() == null ? null : asset.owner().displayName(),
                    asset.attributes());
        }
    }

    private final CustomerAssets assets;

    MyAssetController(CustomerAssets assets) {
        this.assets = assets;
    }

    @GetMapping("/api/assets/mine")
    List<MyAssetResponse> mine(@AuthenticationPrincipal SignedInUser signedIn) {
        return assets.mine(signedIn.user()).stream().map(MyAssetResponse::of).toList();
    }
}
