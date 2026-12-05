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
import com.example.backend.platform.supportdesk.domain.CustomerReach;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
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

    public AssetCatalog(Assets assets, AssetTypes types, Users users, VisibleAssets visible) {
        this.assets = assets;
        this.types = types;
        this.users = users;
        this.visible = visible;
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
        return get(viewer, assets.insert(type.id(), draft.name(), ownerOf(viewer, draft), draft.attributesOf(type)));
    }

    @Transactional
    public Asset update(User viewer, AssetId id, AssetDraft draft) {
        var _ = visible.get(viewer, id);
        AssetType type = typeOf(draft);
        List<AssetAttribute> attributes = draft.attributesOf(type);
        assets.update(id, type.id(), draft.name(), ownerOf(viewer, draft), attributes);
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

    private @Nullable UserId ownerOf(User viewer, AssetDraft draft) {
        EmailAddress owner = draft.owner();
        if (owner == null) {
            return null;
        }
        CustomerReach reach = visible.reachOf(viewer);
        return users.findAccountByEmail(owner)
                .map(UserAccount::user)
                .filter(user -> user.role().isStaff() || reach.reaches(user.id()))
                .orElseThrow(() -> new InvalidInputException("no user " + owner.value()))
                .id();
    }
}
