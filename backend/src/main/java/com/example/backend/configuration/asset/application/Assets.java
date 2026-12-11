package com.example.backend.configuration.asset.application;

import com.example.backend.configuration.asset.domain.Asset;
import com.example.backend.configuration.asset.domain.AssetAttribute;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.AssetName;
import com.example.backend.configuration.asset.domain.AssetTypeId;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.CustomerReach;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.Memberships;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public interface Assets {

    List<Asset> search(String query, @Nullable AssetTypeId type, CustomerReach reach, int limit);

    Optional<Asset> findById(AssetId id);

    List<Asset> findByIds(Collection<AssetId> ids);

    AssetId insert(
            AssetTypeId type,
            String name,
            @Nullable UserId owner,
            @Nullable CustomerScopeId customer,
            List<AssetAttribute> attributes);

    void update(
            AssetId id,
            AssetTypeId type,
            String name,
            @Nullable UserId owner,
            @Nullable CustomerScopeId customer,
            List<AssetAttribute> attributes);

    void delete(AssetId id);

    int deleteHeldByCompany(CustomerCompanyId company);

    Set<AssetName> findNamed(Collection<String> names);

    List<Asset> findHeldBy(UserId user, Memberships memberships);

    Set<AssetId> hiddenAmong(Collection<AssetId> ids, CustomerReach reach);
}
