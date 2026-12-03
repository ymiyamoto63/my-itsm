ALTER TABLE services
    ADD COLUMN owner_id uuid,
    ADD FOREIGN KEY (owner_id, tenant_id) REFERENCES users (id, tenant_id) ON DELETE SET NULL (owner_id);

CREATE INDEX services_owner_id_tenant_idx ON services (owner_id, tenant_id);
