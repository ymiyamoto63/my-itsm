CREATE TABLE service_assets (
    tenant_id  uuid NOT NULL DEFAULT current_setting('app.tenant_id')::uuid REFERENCES tenants (id),
    service_id uuid NOT NULL,
    asset_id   uuid NOT NULL,
    PRIMARY KEY (service_id, asset_id),
    FOREIGN KEY (service_id, tenant_id) REFERENCES services (id, tenant_id) ON DELETE CASCADE,
    FOREIGN KEY (asset_id, tenant_id) REFERENCES assets (id, tenant_id) ON DELETE CASCADE
);

CREATE INDEX service_assets_service_id_tenant_idx ON service_assets (service_id, tenant_id);
CREATE INDEX service_assets_asset_id_tenant_idx ON service_assets (asset_id, tenant_id);
CREATE INDEX service_assets_tenant_id_idx ON service_assets (tenant_id);

ALTER TABLE service_assets ENABLE ROW LEVEL SECURITY;
ALTER TABLE service_assets FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON service_assets
    USING (tenant_id = current_setting('app.tenant_id')::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id')::uuid);
CREATE POLICY service_account_visibility ON service_assets AS RESTRICTIVE
    USING (asset_is_visible(asset_id))
    WITH CHECK (asset_is_visible(asset_id));
