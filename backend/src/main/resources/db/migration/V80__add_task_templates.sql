CREATE TABLE request_type_tasks (
    id              uuid PRIMARY KEY DEFAULT uuidv7(),
    tenant_id       uuid NOT NULL DEFAULT current_setting('app.tenant_id')::uuid REFERENCES tenants (id),
    request_type_id uuid NOT NULL,
    position        integer NOT NULL,
    title           text NOT NULL,
    team_id         uuid,
    UNIQUE (request_type_id, position),
    FOREIGN KEY (request_type_id, tenant_id) REFERENCES request_types (id, tenant_id) ON DELETE CASCADE,
    FOREIGN KEY (team_id, tenant_id) REFERENCES teams (id, tenant_id) ON DELETE SET NULL (team_id),
    CONSTRAINT request_type_tasks_title_is_not_blank CHECK (btrim(title) <> '')
);

CREATE INDEX request_type_tasks_request_type_id_tenant_idx ON request_type_tasks (request_type_id, tenant_id);
CREATE INDEX request_type_tasks_team_id_tenant_idx ON request_type_tasks (team_id, tenant_id);
CREATE INDEX request_type_tasks_tenant_id_idx ON request_type_tasks (tenant_id);

ALTER TABLE request_type_tasks ENABLE ROW LEVEL SECURITY;
ALTER TABLE request_type_tasks FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON request_type_tasks
    USING (tenant_id = current_setting('app.tenant_id')::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id')::uuid);

ALTER TABLE request_tasks ALTER COLUMN created_by DROP NOT NULL;
