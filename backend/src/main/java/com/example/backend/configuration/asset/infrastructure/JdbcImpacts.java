package com.example.backend.configuration.asset.infrastructure;

import com.example.backend.configuration.asset.application.Impacts;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.AssetRef;
import com.example.backend.configuration.asset.domain.ImpactedAsset;
import com.example.backend.platform.itservice.domain.CustomerReach;
import com.example.backend.platform.itservice.domain.ItServiceId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcImpacts implements Impacts {

    private static final String DEPENDENTS = """
            WITH RECURSIVE impacted (id, distance) AS (
                SELECT start.id, 0 FROM unnest(CAST(:starts AS uuid[])) AS start (id)
                UNION
                SELECT r.from_id, i.distance + 1
                FROM asset_relations r
                JOIN impacted i ON r.to_id = i.id
                WHERE i.distance < :depth
            )
            """;

    private final JdbcClient jdbc;

    JdbcImpacts(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ImpactedAsset> dependentsOf(AssetId asset, CustomerReach reach, int depth, int limit) {
        return jdbc.sql(DEPENDENTS + """
                        SELECT a.id, a.name, t.name AS type_name, min(i.distance) AS distance
                        FROM impacted i
                        JOIN assets a ON a.id = i.id
                        JOIN asset_types t ON t.id = a.type_id
                        LEFT JOIN users owner ON owner.id = a.owner_id
                        WHERE a.id <> :start
                          AND (:everyone OR
                        """ + JdbcAssets.SERVED + """
                          )
                        GROUP BY a.id, a.name, t.name
                        ORDER BY min(i.distance), lower(t.name), lower(a.name)
                        LIMIT :limit
                        """)
                .param("starts", new UUID[] {asset.value()})
                .param("start", asset.value())
                .param("depth", depth)
                .param("limit", limit)
                .param("everyone", reach.everyone())
                .param("served", JdbcAssets.served(reach))
                .param("organizations", JdbcAssets.organizations(reach))
                .query((rs, row) -> new ImpactedAsset(
                        new AssetRef(
                                new AssetId(rs.getObject("id", UUID.class)),
                                rs.getString("name"),
                                rs.getString("type_name")),
                        rs.getInt("distance")))
                .list();
    }

    @Override
    public Set<ItServiceId> servicesAffectedBy(Set<AssetId> assets, int depth) {
        return jdbc.sql(DEPENDENTS + """
                        SELECT DISTINCT s.service_id
                        FROM impacted i
                        JOIN service_assets s ON s.asset_id = i.id
                        """)
                .param("starts", assets.stream().map(AssetId::value).toArray(UUID[]::new))
                .param("depth", depth)
                .query((rs, row) -> new ItServiceId(rs.getObject("service_id", UUID.class)))
                .set();
    }
}
