package com.example.backend.asset.application;

import com.example.backend.asset.domain.Asset;
import com.example.backend.asset.domain.AssetAttribute;
import com.example.backend.asset.domain.AssetId;
import com.example.backend.asset.domain.AssetTypeId;
import com.example.backend.identity.domain.UserId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface Assets {

    List<Asset> search(String query, @Nullable AssetTypeId type, int limit);

    Optional<Asset> findById(AssetId id);

    List<Asset> findByIds(Collection<AssetId> ids);

    AssetId insert(AssetTypeId type, String name, @Nullable UserId owner, List<AssetAttribute> attributes);

    void update(AssetId id, AssetTypeId type, String name, @Nullable UserId owner, List<AssetAttribute> attributes);

    boolean delete(AssetId id);
}
