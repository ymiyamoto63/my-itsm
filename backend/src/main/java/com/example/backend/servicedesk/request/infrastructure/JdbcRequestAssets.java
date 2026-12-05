package com.example.backend.servicedesk.request.infrastructure;

import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.application.RequestAssets;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestAssets implements RequestAssets {

    private final JdbcClient jdbc;

    JdbcRequestAssets(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<AssetId> findAssetsOf(RequestId request) {
        return jdbc.sql("SELECT asset_id FROM request_assets WHERE request_id = :request")
                .param("request", request.value())
                .query((rs, rowNum) -> new AssetId(rs.getObject("asset_id", UUID.class)))
                .list();
    }

    @Override
    public void replace(RequestId request, Set<AssetId> assets) {
        UUID[] ids = assets.stream().map(AssetId::value).toArray(UUID[]::new);
        jdbc.sql("DELETE FROM request_assets WHERE request_id = :request AND NOT asset_id = ANY(:assets)")
                .param("request", request.value())
                .param("assets", ids)
                .update();
        jdbc.sql("""
                        INSERT INTO request_assets (request_id, asset_id)
                        SELECT :request, unnest(CAST(:assets AS uuid[]))
                        ON CONFLICT DO NOTHING
                        """).param("request", request.value()).param("assets", ids).update();
    }

    @Override
    public List<RequestKey> findRequestsUsing(AssetId asset) {
        return jdbc.sql("""
                        SELECT p.key, r.number
                        FROM request_assets ra
                        JOIN service_requests r ON r.id = ra.request_id
                        JOIN support_desks p ON p.id = r.support_desk_id
                        WHERE ra.asset_id = :asset
                        """)
                .param("asset", asset.value())
                .query((rs, rowNum) -> new RequestKey(new SupportDeskKey(rs.getString("key")), rs.getInt("number")))
                .list();
    }
}
