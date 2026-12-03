package com.example.backend.asset.infrastructure;

import com.example.backend.asset.application.Assets;
import com.example.backend.asset.domain.Asset;
import com.example.backend.asset.domain.AssetAttribute;
import com.example.backend.asset.domain.AssetId;
import com.example.backend.asset.domain.AssetOwner;
import com.example.backend.asset.domain.AssetTypeId;
import com.example.backend.identity.domain.UserId;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.tenant.application.CurrentServiceAccounts;
import com.example.backend.tenant.domain.ServiceAccountId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class JdbcAssets implements Assets {

    private static final TypeReference<List<AssetAttribute>> ATTRIBUTES = new TypeReference<>() {};

    private static final String SELECT = """
            SELECT a.id, a.service_account_id, a.type_id, t.name AS type_name, a.name, a.attributes, a.created_at, a.updated_at,
                   a.owner_id, owner.display_name AS owner_name, owner.email AS owner_email
            FROM assets a
            JOIN asset_types t ON t.id = a.type_id
            LEFT JOIN users owner ON owner.id = a.owner_id
            """;

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcAssets(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public List<Asset> search(String query, @Nullable AssetTypeId type, int limit) {
        return jdbc.sql(SELECT + """
                        WHERE (CAST(:type AS uuid) IS NULL OR a.type_id = :type)
                          AND (:query = ''
                               OR strpos(lower(a.name), lower(:query)) > 0
                               OR strpos(lower(COALESCE(owner.display_name, '')), lower(:query)) > 0
                               OR strpos(lower(COALESCE(owner.email, '')), lower(:query)) > 0
                               OR EXISTS (SELECT 1 FROM jsonb_array_elements(a.attributes) attribute
                                          WHERE strpos(lower(attribute ->> 'value'), lower(:query)) > 0))
                        ORDER BY lower(t.name), lower(a.name)
                        LIMIT :limit
                        """)
                .param("type", type == null ? null : type.value())
                .param("query", query)
                .param("limit", limit)
                .query(this::asset)
                .list();
    }

    @Override
    public Optional<Asset> findById(AssetId id) {
        return jdbc.sql(SELECT + "WHERE a.id = :id")
                .param("id", id.value())
                .query(this::asset)
                .optional();
    }

    @Override
    public List<Asset> findByIds(Collection<AssetId> ids) {
        return jdbc.sql(SELECT + "WHERE a.id = ANY(:ids) ORDER BY lower(t.name), lower(a.name)")
                .param("ids", ids.stream().map(AssetId::value).toArray(UUID[]::new))
                .query(this::asset)
                .list();
    }

    @Override
    public AssetId insert(AssetTypeId type, String name, @Nullable UserId owner, List<AssetAttribute> attributes) {
        try {
            return new AssetId(jdbc.sql("""
                            INSERT INTO assets (type_id, name, owner_id, attributes, service_account_id)
                            VALUES (:type, :name, :owner, CAST(:attributes AS jsonb), :serviceAccount)
                            RETURNING id
                            """)
                    .param("type", type.value())
                    .param(
                            "serviceAccount",
                            CurrentServiceAccounts.requireTarget().value())
                    .param("name", name)
                    .param("owner", owner == null ? null : owner.value())
                    .param("attributes", json.writeValueAsString(attributes))
                    .query(UUID.class)
                    .single());
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
    }

    @Override
    public void update(
            AssetId id, AssetTypeId type, String name, @Nullable UserId owner, List<AssetAttribute> attributes) {
        try {
            jdbc.sql("""
                            UPDATE assets
                            SET type_id = :type, name = :name, owner_id = :owner,
                                attributes = CAST(:attributes AS jsonb), updated_at = now()
                            WHERE id = :id
                            """)
                    .param("id", id.value())
                    .param("type", type.value())
                    .param("name", name)
                    .param("owner", owner == null ? null : owner.value())
                    .param("attributes", json.writeValueAsString(attributes))
                    .update();
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
    }

    @Override
    public boolean delete(AssetId id) {
        return jdbc.sql("DELETE FROM assets WHERE id = :id")
                        .param("id", id.value())
                        .update()
                > 0;
    }

    private Asset asset(ResultSet rs, int rowNum) throws SQLException {
        UUID owner = rs.getObject("owner_id", UUID.class);
        return new Asset(
                new AssetId(rs.getObject("id", UUID.class)),
                new ServiceAccountId(rs.getObject("service_account_id", UUID.class)),
                new AssetTypeId(rs.getObject("type_id", UUID.class)),
                rs.getString("type_name"),
                rs.getString("name"),
                owner == null
                        ? null
                        : new AssetOwner(new UserId(owner), rs.getString("owner_name"), rs.getString("owner_email")),
                json.readValue(rs.getString("attributes"), ATTRIBUTES),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("updated_at", OffsetDateTime.class).toInstant());
    }

    private static ConflictException nameTaken(String name) {
        return new ConflictException("an asset of this type is already named " + name);
    }
}
