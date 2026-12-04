package com.example.backend.asset.application;

import com.example.backend.asset.domain.Asset;
import com.example.backend.asset.domain.AssetAttribute;
import com.example.backend.asset.domain.AssetId;
import com.example.backend.asset.domain.AssetTypeId;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.CustomerReach;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public interface Assets {

    List<Asset> search(String query, @Nullable AssetTypeId type, CustomerReach reach, int limit);

    Optional<Asset> findById(AssetId id);

    List<Asset> findByIds(Collection<AssetId> ids);

    AssetId insert(AssetTypeId type, String name, @Nullable UserId owner, List<AssetAttribute> attributes);

    void update(AssetId id, AssetTypeId type, String name, @Nullable UserId owner, List<AssetAttribute> attributes);

    void delete(AssetId id);

    Set<AssetId> hiddenAmong(Collection<AssetId> ids, CustomerReach reach);
}
