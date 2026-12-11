package com.example.backend.itsm.affectedservice.application;

import com.example.backend.configuration.asset.application.ImpactAnalysis;
import com.example.backend.configuration.servicecatalog.application.CatalogEntries;
import com.example.backend.configuration.servicecatalog.domain.CatalogEntry;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.request.application.RequestAssets;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class AffectedServices {

    public static final int MAX_SERVICES = 10;

    private final RequestChanges changes;
    private final ServiceRequests requests;
    private final RequestServices links;
    private final CatalogEntries services;
    private final AgentScope scope;
    private final RequestAssets assets;
    private final ImpactAnalysis impact;

    public AffectedServices(
            RequestChanges changes,
            ServiceRequests requests,
            RequestServices links,
            CatalogEntries services,
            AgentScope scope,
            RequestAssets assets,
            ImpactAnalysis impact) {
        this.changes = changes;
        this.requests = requests;
        this.links = links;
        this.services = services;
        this.scope = scope;
        this.assets = assets;
        this.impact = impact;
    }

    @Transactional(readOnly = true)
    public List<CatalogEntry> servicesOf(RequestKey key) {
        return services.findByIds(links.findServicesOf(changes.get(key).id()));
    }

    @Transactional(readOnly = true)
    public List<CatalogEntry> suggestedFor(RequestKey key) {
        ServiceRequest request = changes.get(key);
        Set<ItServiceId> linked = links.findServicesOf(request.id());
        return impact.servicesAffectedBy(Set.copyOf(assets.findAssetsOf(request.id()))).stream()
                .filter(service -> !linked.contains(service.id()))
                .toList();
    }

    @Transactional
    public List<CatalogEntry> link(RequestKey key, Set<ItServiceId> ids) {
        ServiceRequest request = changes.editable(key);
        if (ids.size() > MAX_SERVICES) {
            throw new InvalidInputException("a request affects at most " + MAX_SERVICES + " services");
        }
        List<CatalogEntry> found = services.findByIds(ids);
        if (found.size() != ids.size()) {
            throw new InvalidInputException("some of the services do not exist");
        }
        links.replace(request.id(), ids);
        return found;
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> openRequestsAffecting(User viewer, ItServiceId service) {
        if (services.find(service).isEmpty()) {
            throw new NotFoundException("no service " + service.value());
        }
        Set<ItServiceKey> closed = scope.closedTo(viewer);
        return requests.findByKeys(links.findRequestsAffecting(service)).stream()
                .filter(request -> request.status().category().isOpen())
                .filter(request -> !closed.contains(request.key().itService()))
                .sorted(Comparator.comparing(ServiceRequest::updatedAt).reversed())
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<ItServiceId, Integer> openRequestCounts() {
        Map<RequestKey, Set<ItServiceId>> all = links.findAll();
        Set<RequestKey> open = requests.findByKeys(List.copyOf(all.keySet())).stream()
                .filter(request -> request.status().category().isOpen())
                .map(ServiceRequest::key)
                .collect(Collectors.toSet());
        Map<ItServiceId, Integer> counts = new HashMap<>();
        all.forEach((key, services) -> {
            if (open.contains(key)) {
                services.forEach(service -> counts.merge(service, 1, Integer::sum));
            }
        });
        return counts;
    }
}
