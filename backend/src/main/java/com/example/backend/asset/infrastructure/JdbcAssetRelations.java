package com.example.backend.asset.infrastructure;

import com.example.backend.asset.application.AssetRelations;
import com.example.backend.asset.domain.AssetId;
import com.example.backend.asset.domain.AssetRef;
import com.example.backend.asset.domain.AssetRelation;
import com.example.backend.asset.domain.AssetRelationId;
import com.example.backend.asset.domain.AssetRelationKind;
import com.example.backend.shared.domain.ConflictException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcAssetRelations implements AssetRelations {

    private final JdbcClient jdbc;

    JdbcAssetRelations(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<AssetRelation> findAround(AssetId asset) {
        return jdbc.sql("""
                        SELECT r.id, r.kind,
                               f.id AS from_id, f.name AS from_name, ft.name AS from_type,
                               t.id AS to_id, t.name AS to_name, tt.name AS to_type
                        FROM asset_relations r
                        JOIN assets f ON f.id = r.from_id
                        JOIN asset_types ft ON ft.id = f.type_id
                        JOIN assets t ON t.id = r.to_id
                        JOIN asset_types tt ON tt.id = t.type_id
                        WHERE r.from_id = :asset OR r.to_id = :asset
                        ORDER BY r.created_at, r.id
                        """)
                .param("asset", asset.value())
                .query(JdbcAssetRelations::relation)
                .list();
    }

    @Override
    public int countAround(AssetId asset) {
        return jdbc.sql("SELECT count(*) FROM asset_relations WHERE from_id = :asset OR to_id = :asset")
                .param("asset", asset.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public AssetRelationId insert(AssetId from, AssetId to, AssetRelationKind kind) {
        try {
            return new AssetRelationId(jdbc.sql("""
                            INSERT INTO asset_relations (from_id, to_id, kind)
                            VALUES (:from, :to, :kind)
                            RETURNING id
                            """)
                    .param("from", from.value())
                    .param("to", to.value())
                    .param("kind", kind.name())
                    .query(UUID.class)
                    .single());
        } catch (DuplicateKeyException e) {
            throw new ConflictException("the assets are already related");
        }
    }

    @Override
    public boolean delete(AssetId asset, AssetRelationId id) {
        return jdbc.sql("DELETE FROM asset_relations WHERE id = :id AND (from_id = :asset OR to_id = :asset)")
                        .param("id", id.value())
                        .param("asset", asset.value())
                        .update()
                == 1;
    }

    private static AssetRelation relation(ResultSet rs, int row) throws SQLException {
        return new AssetRelation(
                new AssetRelationId(rs.getObject("id", UUID.class)),
                AssetRelationKind.valueOf(rs.getString("kind")),
                new AssetRef(
                        new AssetId(rs.getObject("from_id", UUID.class)),
                        rs.getString("from_name"),
                        rs.getString("from_type")),
                new AssetRef(
                        new AssetId(rs.getObject("to_id", UUID.class)),
                        rs.getString("to_name"),
                        rs.getString("to_type")));
    }
}
