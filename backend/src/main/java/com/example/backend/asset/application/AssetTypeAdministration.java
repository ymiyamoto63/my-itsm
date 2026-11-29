package com.example.backend.asset.application;

import com.example.backend.asset.domain.AssetType;
import com.example.backend.asset.domain.AssetTypeDraft;
import com.example.backend.asset.domain.AssetTypeId;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class AssetTypeAdministration {

    private final AssetTypes types;

    public AssetTypeAdministration(AssetTypes types) {
        this.types = types;
    }

    @Transactional
    public AssetType create(AssetTypeDraft draft) {
        return types.insert(draft);
    }

    @Transactional
    public AssetType update(AssetTypeId id, AssetTypeDraft draft) {
        if (!types.update(id, draft)) {
            throw notFound(id);
        }
        return new AssetType(id, draft.name(), draft.attributes());
    }

    @Transactional
    public void delete(AssetTypeId id) {
        if (!types.delete(id)) {
            throw notFound(id);
        }
    }

    private static NotFoundException notFound(AssetTypeId id) {
        return new NotFoundException("no asset type " + id.value());
    }
}
