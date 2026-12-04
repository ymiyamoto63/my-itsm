package com.example.backend.configuration.asset.infrastructure;

import com.example.backend.configuration.asset.application.ServiceAssets;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.AssetRef;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcServiceAssets implements ServiceAssets {

    private final JdbcClient jdbc;

    JdbcServiceAssets(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<AssetRef> findAssetsOf(ItServiceId service) {
        return jdbc.sql("""
                        SELECT a.id, a.name, t.name AS type_name
                        FROM service_assets s
                        JOIN assets a ON a.id = s.asset_id
                        JOIN asset_types t ON t.id = a.type_id
                        WHERE s.service_id = :service
                        ORDER BY lower(t.name), lower(a.name)
                        """)
                .param("service", service.value())
                .query((rs, row) -> new AssetRef(
                        new AssetId(rs.getObject("id", UUID.class)), rs.getString("name"), rs.getString("type_name")))
                .list();
    }

    @Override
    public Set<ItServiceId> findServicesOf(AssetId asset) {
        return jdbc.sql("SELECT service_id FROM service_assets WHERE asset_id = :asset")
                .param("asset", asset.value())
                .query((rs, row) -> new ItServiceId(rs.getObject("service_id", UUID.class)))
                .set();
    }

    @Override
    public void replace(ItServiceId service, Set<AssetId> assets) {
        UUID[] ids = assets.stream().map(AssetId::value).toArray(UUID[]::new);
        jdbc.sql("DELETE FROM service_assets WHERE service_id = :service AND asset_id <> ALL(:assets)")
                .param("service", service.value())
                .param("assets", ids)
                .update();
        jdbc.sql("""
                        INSERT INTO service_assets (service_id, asset_id)
                        SELECT :service, unnest(:assets)
                        ON CONFLICT DO NOTHING
                        """).param("service", service.value()).param("assets", ids).update();
    }
}
