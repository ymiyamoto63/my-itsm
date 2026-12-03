CREATE TABLE asset_relations (
    id         uuid PRIMARY KEY DEFAULT uuidv7(),
    tenant_id  uuid NOT NULL DEFAULT current_setting('app.tenant_id')::uuid REFERENCES tenants (id),
    from_id    uuid NOT NULL,
    to_id      uuid NOT NULL,
    kind       text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (from_id, tenant_id) REFERENCES assets (id, tenant_id) ON DELETE CASCADE,
    FOREIGN KEY (to_id, tenant_id) REFERENCES assets (id, tenant_id) ON DELETE CASCADE,
    CONSTRAINT asset_relations_kind_is_known CHECK (kind IN ('DEPENDS_ON', 'RUNS_ON', 'PART_OF')),
    CONSTRAINT asset_relations_join_two_assets CHECK (from_id <> to_id),
    CONSTRAINT asset_relations_once UNIQUE (from_id, to_id)
);

CREATE INDEX asset_relations_from_id_tenant_idx ON asset_relations (from_id, tenant_id);
CREATE INDEX asset_relations_to_id_tenant_idx ON asset_relations (to_id, tenant_id);
CREATE INDEX asset_relations_tenant_id_idx ON asset_relations (tenant_id);

ALTER TABLE asset_relations ENABLE ROW LEVEL SECURITY;
ALTER TABLE asset_relations FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON asset_relations
    USING (tenant_id = current_setting('app.tenant_id')::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id')::uuid);
CREATE POLICY service_account_visibility ON asset_relations AS RESTRICTIVE
    USING (asset_is_visible(from_id) AND asset_is_visible(to_id))
    WITH CHECK (asset_is_visible(from_id) AND asset_is_visible(to_id));
