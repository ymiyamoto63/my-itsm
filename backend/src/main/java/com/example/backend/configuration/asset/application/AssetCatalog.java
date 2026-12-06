package com.example.backend.configuration.asset.application;

import com.example.backend.configuration.asset.domain.Asset;
import com.example.backend.configuration.asset.domain.AssetAttribute;
import com.example.backend.configuration.asset.domain.AssetDraft;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.AssetType;
import com.example.backend.configuration.asset.domain.AssetTypeId;
import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.CustomerReach;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class AssetCatalog {

    public static final int SEARCH_LIMIT = 200;

    private final Assets assets;
    private final AssetTypes types;
    private final Users users;
    private final VisibleAssets visible;
    private final Organizations organizations;

    public AssetCatalog(
            Assets assets, AssetTypes types, Users users, VisibleAssets visible, Organizations organizations) {
        this.assets = assets;
        this.types = types;
        this.users = users;
        this.visible = visible;
        this.organizations = organizations;
    }

    @Transactional(readOnly = true)
    public List<AssetType> types() {
        return types.findAll();
    }

    @Transactional(readOnly = true)
    public List<Asset> search(User viewer, String query, @Nullable AssetTypeId type) {
        return assets.search(query.strip(), type, visible.reachOf(viewer), SEARCH_LIMIT);
    }

    @Transactional(readOnly = true)
    public Asset get(User viewer, AssetId id) {
        return visible.get(viewer, id);
    }

    @Transactional
    public Asset create(User viewer, AssetDraft draft) {
        AssetType type = typeOf(draft);
        CustomerScopeId customer = customerOf(viewer, draft);
        return get(
                viewer,
                assets.insert(
                        type.id(),
                        draft.name(),
                        ownerOf(viewer, draft, customer, null),
                        customer,
                        draft.attributesOf(type)));
    }

    @Transactional
    public Asset update(User viewer, AssetId id, AssetDraft draft) {
        Asset existing = visible.get(viewer, id);
        AssetType type = typeOf(draft);
        List<AssetAttribute> attributes = draft.attributesOf(type);
        CustomerScopeId customer = customerOf(viewer, draft);
        assets.update(id, type.id(), draft.name(), ownerOf(viewer, draft, customer, existing), customer, attributes);
        return get(viewer, id);
    }

    @Transactional
    public void delete(User viewer, AssetId id) {
        assets.delete(visible.get(viewer, id).id());
    }

    private AssetType typeOf(AssetDraft draft) {
        return types.findById(draft.typeId())
                .orElseThrow(() -> new InvalidInputException(
                        "no asset type " + draft.typeId().value()));
    }

    private @Nullable UserId ownerOf(
            User viewer, AssetDraft draft, @Nullable CustomerScopeId customer, @Nullable Asset existing) {
        EmailAddress owner = draft.owner();
        if (owner == null) {
            return null;
        }
        CustomerReach reach = visible.reachOf(viewer);
        User user = users.findAccountByEmail(owner)
                .map(UserAccount::user)
                .filter(found -> found.role().isStaff() || reach.reaches(found.id()))
                .orElseThrow(() -> new InvalidInputException("no user " + owner.value()));
        if (customer != null
                && !user.role().isStaff()
                && !keeps(existing, user.id(), customer)
                && !organizations.membershipsOf(user.id()).include(customer)) {
            throw new InvalidInputException(owner.value() + " does not belong to the asset's customer");
        }
        return user.id();
    }

    private static boolean keeps(@Nullable Asset existing, UserId owner, CustomerScopeId customer) {
        return existing != null
                && existing.owner() != null
                && existing.owner().id().equals(owner)
                && existing.customer() != null
                && existing.customer().ref().equals(customer);
    }

    private @Nullable CustomerScopeId customerOf(User viewer, AssetDraft draft) {
        CustomerScopeId customer = draft.customer();
        if (customer == null) {
            return null;
        }
        if (visible.customerScopesOf(viewer).stream()
                .noneMatch(scope -> scope.ref().equals(customer))) {
            throw new InvalidInputException(
                    "no " + customer.kind().name().toLowerCase(Locale.ROOT) + " " + customer.id());
        }
        return customer;
    }
}
