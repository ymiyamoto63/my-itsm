package com.example.backend.configuration.asset.application;

import com.example.backend.configuration.asset.domain.Asset;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.shared.application.SignedIn;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class CustomerAssets {

    private final Assets assets;
    private final Organizations organizations;

    public CustomerAssets(Assets assets, Organizations organizations) {
        this.assets = assets;
        this.organizations = organizations;
    }

    @Transactional(readOnly = true)
    public List<Asset> mine(User viewer) {
        return assets.findHeldBy(viewer.id(), organizations.membershipsOf(viewer.id()));
    }

    @Transactional(readOnly = true)
    public Set<AssetId> idsOfMine(User viewer) {
        return mine(viewer).stream().map(Asset::id).collect(Collectors.toSet());
    }
}
