package com.example.backend.asset.application;

import com.example.backend.asset.domain.AssetId;
import com.example.backend.asset.domain.Impact;
import com.example.backend.asset.domain.ImpactedAsset;
import com.example.backend.servicecatalog.application.ItServices;
import com.example.backend.servicecatalog.domain.ItService;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ImpactAnalysis {

    public static final int MAX_DEPTH = 10;
    public static final int MAX_LISTED = 200;

    private final Assets assets;
    private final Impacts impacts;
    private final ItServices services;

    public ImpactAnalysis(Assets assets, Impacts impacts, ItServices services) {
        this.assets = assets;
        this.impacts = impacts;
        this.services = services;
    }

    @Transactional(readOnly = true)
    public Impact impactOf(AssetId asset) {
        AssetId id = assets.findById(asset)
                .orElseThrow(() -> new NotFoundException("no asset " + asset.value()))
                .id();
        List<ImpactedAsset> dependents = impacts.dependentsOf(id, MAX_DEPTH, MAX_LISTED + 1);
        return new Impact(
                dependents.stream().limit(MAX_LISTED).toList(),
                dependents.size() > MAX_LISTED,
                servicesAffectedBy(Set.of(id)));
    }

    @Transactional(readOnly = true)
    public List<ItService> servicesAffectedBy(Set<AssetId> failing) {
        if (failing.isEmpty()) {
            return List.of();
        }
        return services.findByIds(impacts.servicesAffectedBy(failing, MAX_DEPTH));
    }
}
