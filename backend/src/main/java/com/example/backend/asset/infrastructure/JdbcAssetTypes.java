package com.example.backend.asset.infrastructure;

import com.example.backend.asset.application.AssetTypes;
import com.example.backend.asset.domain.AssetType;
import com.example.backend.asset.domain.AssetTypeDraft;
import com.example.backend.asset.domain.AssetTypeId;
import com.example.backend.shared.domain.ConflictException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcAssetTypes implements AssetTypes {

    private final JdbcClient jdbc;

    JdbcAssetTypes(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<AssetType> findAll() {
        return jdbc.sql("SELECT id, name, attributes FROM asset_types ORDER BY lower(name)")
                .query(JdbcAssetTypes::type)
                .list();
    }

    @Override
    public Optional<AssetType> findById(AssetTypeId id) {
        return jdbc.sql("SELECT id, name, attributes FROM asset_types WHERE id = :id")
                .param("id", id.value())
                .query(JdbcAssetTypes::type)
                .optional();
    }

    @Override
    public AssetType insert(AssetTypeDraft draft) {
        try {
            return jdbc.sql("""
                            INSERT INTO asset_types (name, attributes) VALUES (:name, :attributes)
                            RETURNING id, name, attributes
                            """)
                    .param("name", draft.name())
                    .param("attributes", draft.attributes().toArray(String[]::new))
                    .query(JdbcAssetTypes::type)
                    .single();
        } catch (DuplicateKeyException e) {
            throw nameTaken(draft);
        }
    }

    @Override
    public boolean update(AssetTypeId id, AssetTypeDraft draft) {
        try {
            return jdbc.sql("UPDATE asset_types SET name = :name, attributes = :attributes WHERE id = :id")
                            .param("id", id.value())
                            .param("name", draft.name())
                            .param("attributes", draft.attributes().toArray(String[]::new))
                            .update()
                    > 0;
        } catch (DuplicateKeyException e) {
            throw nameTaken(draft);
        }
    }

    @Override
    public boolean delete(AssetTypeId id) {
        try {
            return jdbc.sql("DELETE FROM asset_types WHERE id = :id")
                            .param("id", id.value())
                            .update()
                    > 0;
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("asset type " + id.value() + " still has assets");
        }
    }

    private static AssetType type(ResultSet rs, int rowNum) throws SQLException {
        return new AssetType(
                new AssetTypeId(rs.getObject("id", UUID.class)),
                rs.getString("name"),
                Arrays.stream((Object[]) rs.getArray("attributes").getArray())
                        .map(String.class::cast)
                        .toList());
    }

    private static ConflictException nameTaken(AssetTypeDraft draft) {
        return new ConflictException("asset type " + draft.name() + " already exists");
    }
}
