package com.example.backend.request.application;

import com.example.backend.asset.application.Assets;
import com.example.backend.asset.domain.Asset;
import com.example.backend.asset.domain.AssetId;
import com.example.backend.identity.domain.User;
import com.example.backend.project.application.AgentScope;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class AssetLinks {

    public static final int MAX_ASSETS = 20;

    private final RequestChanges changes;
    private final RequestAssets links;
    private final Assets assets;
    private final ServiceRequests requests;
    private final AgentScope scope;

    public AssetLinks(
            RequestChanges changes, RequestAssets links, Assets assets, ServiceRequests requests, AgentScope scope) {
        this.changes = changes;
        this.links = links;
        this.assets = assets;
        this.requests = requests;
        this.scope = scope;
    }

    @Transactional(readOnly = true)
    public List<Asset> assetsOf(RequestKey key) {
        return assets.findByIds(links.findAssetsOf(changes.get(key).id()));
    }

    @Transactional
    public List<Asset> link(RequestKey key, Set<AssetId> ids) {
        ServiceRequest request = changes.get(key);
        if (ids.size() > MAX_ASSETS) {
            throw new InvalidInputException("a request uses at most " + MAX_ASSETS + " assets");
        }
        List<Asset> found = assets.findByIds(ids);
        if (found.size() != ids.size()) {
            throw new InvalidInputException("some of the assets do not exist");
        }
        links.replace(request.id(), ids);
        return found;
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> requestsUsing(User viewer, AssetId asset) {
        if (assets.findById(asset).isEmpty()) {
            throw new NotFoundException("no asset " + asset.value());
        }
        Set<ProjectKey> closed = scope.closedTo(viewer);
        return requests.findByKeys(links.findRequestsUsing(asset)).stream()
                .filter(request -> !closed.contains(request.key().project()))
                .sorted(Comparator.comparing(ServiceRequest::updatedAt).reversed())
                .toList();
    }
}
