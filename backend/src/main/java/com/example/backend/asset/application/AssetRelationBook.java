package com.example.backend.asset.application;

import com.example.backend.asset.domain.AssetId;
import com.example.backend.asset.domain.AssetRelation;
import com.example.backend.asset.domain.AssetRelationId;
import com.example.backend.asset.domain.AssetRelationKind;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class AssetRelationBook {

    public static final int MAX_PER_ASSET = 50;

    private final Assets assets;
    private final AssetRelations relations;

    public AssetRelationBook(Assets assets, AssetRelations relations) {
        this.assets = assets;
        this.relations = relations;
    }

    @Transactional(readOnly = true)
    public List<AssetRelation> around(AssetId asset) {
        return relations.findAround(existing(asset));
    }

    @Transactional
    public AssetRelation relate(AssetId from, AssetId to, AssetRelationKind kind) {
        var _ = existing(from);
        if (from.equals(to)) {
            throw new InvalidInputException("an asset cannot relate to itself");
        }
        if (assets.findById(to).isEmpty()) {
            throw new InvalidInputException("no asset " + to.value());
        }
        if (relations.countAround(from) >= MAX_PER_ASSET || relations.countAround(to) >= MAX_PER_ASSET) {
            throw new InvalidInputException("an asset has at most " + MAX_PER_ASSET + " relations");
        }
        AssetRelationId id = relations.insert(from, to, kind);
        return relations.findAround(from).stream()
                .filter(relation -> relation.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public void unrelate(AssetId asset, AssetRelationId id) {
        if (!relations.delete(existing(asset), id)) {
            throw new NotFoundException("no relation " + id.value() + " of asset " + asset.value());
        }
    }

    private AssetId existing(AssetId asset) {
        return assets.findById(asset)
                .orElseThrow(() -> new NotFoundException("no asset " + asset.value()))
                .id();
    }
}
