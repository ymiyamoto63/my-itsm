package com.example.backend.configuration.asset.application;

import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.AssetRelation;
import com.example.backend.configuration.asset.domain.AssetRelationId;
import com.example.backend.configuration.asset.domain.AssetRelationKind;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class AssetRelationBook {

    public static final int MAX_PER_ASSET = 50;

    private final Assets assets;
    private final AssetRelations relations;
    private final VisibleAssets visible;

    public AssetRelationBook(Assets assets, AssetRelations relations, VisibleAssets visible) {
        this.assets = assets;
        this.relations = relations;
        this.visible = visible;
    }

    @Transactional(readOnly = true)
    public List<AssetRelation> around(User viewer, AssetId asset) {
        List<AssetRelation> found =
                relations.findAround(visible.get(viewer, asset).id());
        Set<AssetId> hidden = visible.hidden(
                viewer,
                found.stream()
                        .flatMap(relation ->
                                Stream.of(relation.from().id(), relation.to().id()))
                        .toList());
        return found.stream()
                .filter(relation -> !hidden.contains(relation.from().id())
                        && !hidden.contains(relation.to().id()))
                .toList();
    }

    @Transactional
    public AssetRelation relate(User viewer, AssetId from, AssetId to, AssetRelationKind kind) {
        var _ = visible.get(viewer, from);
        if (from.equals(to)) {
            throw new InvalidInputException("an asset cannot relate to itself");
        }
        if (assets.findById(to).isEmpty() || !visible.hidden(viewer, Set.of(to)).isEmpty()) {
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
    public void unrelate(User viewer, AssetId asset, AssetRelationId id) {
        if (around(viewer, asset).stream().noneMatch(relation -> relation.id().equals(id))) {
            throw new NotFoundException("no relation " + id.value() + " of asset " + asset.value());
        }
        relations.delete(id);
    }
}
