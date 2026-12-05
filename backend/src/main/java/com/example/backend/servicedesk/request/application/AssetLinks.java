package com.example.backend.servicedesk.request.application;

import com.example.backend.configuration.asset.application.Assets;
import com.example.backend.configuration.asset.application.VisibleAssets;
import com.example.backend.configuration.asset.domain.Asset;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.AgentScope;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class AssetLinks {

    public static final int MAX_ASSETS = 20;

    private final RequestChanges changes;
    private final RequestAssets links;
    private final Assets assets;
    private final VisibleAssets visible;
    private final ServiceRequests requests;
    private final AgentScope scope;

    public AssetLinks(
            RequestChanges changes,
            RequestAssets links,
            Assets assets,
            VisibleAssets visible,
            ServiceRequests requests,
            AgentScope scope) {
        this.changes = changes;
        this.links = links;
        this.assets = assets;
        this.visible = visible;
        this.requests = requests;
        this.scope = scope;
    }

    @Transactional(readOnly = true)
    public List<Asset> assetsOf(User viewer, RequestKey key) {
        List<Asset> found = assets.findByIds(links.findAssetsOf(changes.get(key).id()));
        Set<AssetId> hidden =
                visible.hidden(viewer, found.stream().map(Asset::id).toList());
        return found.stream().filter(asset -> !hidden.contains(asset.id())).toList();
    }

    @Transactional
    public List<Asset> link(User viewer, RequestKey key, Set<AssetId> ids) {
        ServiceRequest request = changes.get(key);
        if (ids.size() > MAX_ASSETS) {
            throw new InvalidInputException("a request uses at most " + MAX_ASSETS + " assets");
        }
        List<Asset> found = assets.findByIds(ids);
        if (found.size() != ids.size() || !visible.hidden(viewer, ids).isEmpty()) {
            throw new InvalidInputException("some of the assets do not exist");
        }
        Set<AssetId> kept = visible.hidden(viewer, links.findAssetsOf(request.id()));
        links.replace(request.id(), Stream.concat(ids.stream(), kept.stream()).collect(Collectors.toSet()));
        return found;
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> requestsUsing(User viewer, AssetId asset) {
        var _ = visible.get(viewer, asset);
        Set<SupportDeskKey> closed = scope.closedTo(viewer);
        return requests.findByKeys(links.findRequestsUsing(asset)).stream()
                .filter(request -> !closed.contains(request.key().supportDesk()))
                .sorted(Comparator.comparing(ServiceRequest::updatedAt).reversed())
                .toList();
    }
}
