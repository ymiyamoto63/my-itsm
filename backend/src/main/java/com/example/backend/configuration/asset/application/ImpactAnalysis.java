package com.example.backend.configuration.asset.application;

import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.Impact;
import com.example.backend.configuration.asset.domain.ImpactedAsset;
import com.example.backend.configuration.servicecatalog.application.CatalogEntries;
import com.example.backend.configuration.servicecatalog.domain.CatalogEntry;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.StaffOnly;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ImpactAnalysis {

    public static final int MAX_DEPTH = 10;
    public static final int MAX_LISTED = 200;

    private final Impacts impacts;
    private final CatalogEntries services;
    private final VisibleAssets visible;

    public ImpactAnalysis(Impacts impacts, CatalogEntries services, VisibleAssets visible) {
        this.impacts = impacts;
        this.services = services;
        this.visible = visible;
    }

    @Transactional(readOnly = true)
    public Impact impactOf(User viewer, AssetId asset) {
        AssetId id = visible.get(viewer, asset).id();
        List<ImpactedAsset> dependents = impacts.dependentsOf(id, MAX_DEPTH, MAX_LISTED + 1);
        Set<AssetId> hidden = visible.hidden(
                viewer,
                dependents.stream().map(dependent -> dependent.asset().id()).toList());
        return new Impact(
                dependents.stream()
                        .filter(dependent -> !hidden.contains(dependent.asset().id()))
                        .limit(MAX_LISTED)
                        .toList(),
                dependents.size() > MAX_LISTED,
                servicesAffectedBy(Set.of(id)));
    }

    @Transactional(readOnly = true)
    public List<CatalogEntry> servicesAffectedBy(Set<AssetId> failing) {
        if (failing.isEmpty()) {
            return List.of();
        }
        return services.findByIds(impacts.servicesAffectedBy(failing, MAX_DEPTH));
    }
}
