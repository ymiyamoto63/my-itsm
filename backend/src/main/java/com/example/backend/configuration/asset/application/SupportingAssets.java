package com.example.backend.configuration.asset.application;

import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.AssetRef;
import com.example.backend.configuration.servicecatalog.application.CatalogEntries;
import com.example.backend.configuration.servicecatalog.domain.CatalogEntry;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class SupportingAssets {

    public static final int MAX_PER_SERVICE = 100;

    private final ServiceAssets links;
    private final CatalogEntries services;
    private final Assets assets;
    private final VisibleAssets visible;

    public SupportingAssets(ServiceAssets links, CatalogEntries services, Assets assets, VisibleAssets visible) {
        this.links = links;
        this.services = services;
        this.assets = assets;
        this.visible = visible;
    }

    @Transactional(readOnly = true)
    public List<AssetRef> assetsOf(User viewer, ItServiceId service) {
        List<AssetRef> found = links.findAssetsOf(existing(service));
        Set<AssetId> hidden =
                visible.hidden(viewer, found.stream().map(AssetRef::id).toList());
        return found.stream().filter(asset -> !hidden.contains(asset.id())).toList();
    }

    @Transactional
    public List<AssetRef> link(User viewer, ItServiceId service, Set<AssetId> ids) {
        ItServiceId id = existing(service);
        if (ids.size() > MAX_PER_SERVICE) {
            throw new InvalidInputException("a service rests on at most " + MAX_PER_SERVICE + " assets");
        }
        if (assets.findByIds(ids).size() != ids.size()
                || !visible.hidden(viewer, ids).isEmpty()) {
            throw new InvalidInputException("no such asset");
        }
        Set<AssetId> kept = visible.hidden(
                viewer, links.findAssetsOf(id).stream().map(AssetRef::id).toList());
        links.replace(id, Stream.concat(ids.stream(), kept.stream()).collect(Collectors.toSet()));
        return assetsOf(viewer, service);
    }

    @Transactional(readOnly = true)
    public List<CatalogEntry> servicesOf(User viewer, AssetId asset) {
        return services.findByIds(
                links.findServicesOf(visible.get(viewer, asset).id()));
    }

    private ItServiceId existing(ItServiceId service) {
        return services.find(service)
                .orElseThrow(() -> new NotFoundException("no service " + service.value()))
                .id();
    }
}
