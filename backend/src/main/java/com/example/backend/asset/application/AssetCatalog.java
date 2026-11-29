package com.example.backend.asset.application;

import com.example.backend.asset.domain.Asset;
import com.example.backend.asset.domain.AssetAttribute;
import com.example.backend.asset.domain.AssetDraft;
import com.example.backend.asset.domain.AssetId;
import com.example.backend.asset.domain.AssetType;
import com.example.backend.asset.domain.AssetTypeId;
import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.UserId;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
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

    public AssetCatalog(Assets assets, AssetTypes types, Users users) {
        this.assets = assets;
        this.types = types;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<AssetType> types() {
        return types.findAll();
    }

    @Transactional(readOnly = true)
    public List<Asset> search(String query, @Nullable AssetTypeId type) {
        return assets.search(query.strip(), type, SEARCH_LIMIT);
    }

    @Transactional(readOnly = true)
    public Asset get(AssetId id) {
        return assets.findById(id).orElseThrow(() -> notFound(id));
    }

    @Transactional
    public Asset create(AssetDraft draft) {
        AssetType type = typeOf(draft);
        return get(assets.insert(type.id(), draft.name(), ownerOf(draft), draft.attributesOf(type)));
    }

    @Transactional
    public Asset update(AssetId id, AssetDraft draft) {
        AssetType type = typeOf(draft);
        List<AssetAttribute> attributes = draft.attributesOf(type);
        assets.update(id, type.id(), draft.name(), ownerOf(draft), attributes);
        return get(id);
    }

    @Transactional
    public void delete(AssetId id) {
        if (!assets.delete(id)) {
            throw notFound(id);
        }
    }

    private AssetType typeOf(AssetDraft draft) {
        return types.findById(draft.typeId())
                .orElseThrow(() -> new InvalidInputException(
                        "no asset type " + draft.typeId().value()));
    }

    private @Nullable UserId ownerOf(AssetDraft draft) {
        EmailAddress owner = draft.owner();
        if (owner == null) {
            return null;
        }
        return users.findAccountByEmail(owner)
                .map(UserAccount::user)
                .orElseThrow(() -> new InvalidInputException("no user " + owner.value()))
                .id();
    }

    private static NotFoundException notFound(AssetId id) {
        return new NotFoundException("no asset " + id.value());
    }
}
