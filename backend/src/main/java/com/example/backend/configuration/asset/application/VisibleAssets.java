package com.example.backend.configuration.asset.application;

import com.example.backend.configuration.asset.domain.Asset;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.itservice.domain.CustomerReach;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class VisibleAssets {

    private final Assets assets;
    private final ItServiceReach reach;

    public VisibleAssets(Assets assets, ItServiceReach reach) {
        this.assets = assets;
        this.reach = reach;
    }

    @Transactional(readOnly = true)
    public CustomerReach reachOf(User viewer) {
        return reach.customersOf(viewer);
    }

    @Transactional(readOnly = true)
    public List<CustomerScope> customerScopesOf(User viewer) {
        return reach.customerScopesOf(viewer);
    }

    @Transactional(readOnly = true)
    public Asset get(User viewer, AssetId id) {
        return assets.findById(id)
                .filter(asset -> hidden(viewer, Set.of(id)).isEmpty())
                .orElseThrow(() -> new NotFoundException("no asset " + id.value()));
    }

    @Transactional(readOnly = true)
    public Set<AssetId> hidden(User viewer, Collection<AssetId> ids) {
        return assets.hiddenAmong(ids, reachOf(viewer));
    }
}
