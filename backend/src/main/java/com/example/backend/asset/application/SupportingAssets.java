package com.example.backend.asset.application;

import com.example.backend.asset.domain.AssetId;
import com.example.backend.asset.domain.AssetRef;
import com.example.backend.servicecatalog.application.ItServices;
import com.example.backend.servicecatalog.domain.ItService;
import com.example.backend.servicecatalog.domain.ItServiceId;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class SupportingAssets {

    public static final int MAX_PER_SERVICE = 100;

    private final ServiceAssets links;
    private final ItServices services;
    private final Assets assets;

    public SupportingAssets(ServiceAssets links, ItServices services, Assets assets) {
        this.links = links;
        this.services = services;
        this.assets = assets;
    }

    @Transactional(readOnly = true)
    public List<AssetRef> assetsOf(ItServiceId service) {
        return links.findAssetsOf(existing(service));
    }

    @Transactional
    public List<AssetRef> link(ItServiceId service, Set<AssetId> ids) {
        ItServiceId id = existing(service);
        if (ids.size() > MAX_PER_SERVICE) {
            throw new InvalidInputException("a service rests on at most " + MAX_PER_SERVICE + " assets");
        }
        if (assets.findByIds(ids).size() != ids.size()) {
            throw new InvalidInputException("no such asset");
        }
        links.replace(id, ids);
        return links.findAssetsOf(id);
    }

    @Transactional(readOnly = true)
    public List<ItService> servicesOf(AssetId asset) {
        AssetId id = assets.findById(asset)
                .orElseThrow(() -> new NotFoundException("no asset " + asset.value()))
                .id();
        return services.findByIds(links.findServicesOf(id));
    }

    private ItServiceId existing(ItServiceId service) {
        return services.find(service)
                .orElseThrow(() -> new NotFoundException("no service " + service.value()))
                .id();
    }
}
