CREATE TABLE request_tasks (
    id           uuid PRIMARY KEY DEFAULT uuidv7(),
    tenant_id    uuid NOT NULL DEFAULT current_setting('app.tenant_id')::uuid REFERENCES tenants (id),
    request_id   uuid NOT NULL,
    title        text NOT NULL,
    team_id      uuid,
    assignee_id  uuid,
    status       text NOT NULL,
    created_by   uuid NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz,
    FOREIGN KEY (request_id, tenant_id) REFERENCES service_requests (id, tenant_id) ON DELETE CASCADE,
    FOREIGN KEY (team_id, tenant_id) REFERENCES teams (id, tenant_id) ON DELETE SET NULL (team_id),
    FOREIGN KEY (assignee_id, tenant_id) REFERENCES users (id, tenant_id),
    FOREIGN KEY (created_by, tenant_id) REFERENCES users (id, tenant_id),
    CONSTRAINT request_tasks_status_is_known CHECK (status IN ('TODO', 'IN_PROGRESS', 'DONE')),
    CONSTRAINT request_tasks_title_is_not_blank CHECK (btrim(title) <> ''),
    CONSTRAINT request_tasks_are_completed_when_done CHECK ((status = 'DONE') = (completed_at IS NOT NULL))
);

CREATE INDEX request_tasks_request_id_tenant_idx ON request_tasks (request_id, tenant_id);
CREATE INDEX request_tasks_team_id_tenant_idx ON request_tasks (team_id, tenant_id);
CREATE INDEX request_tasks_assignee_id_tenant_idx ON request_tasks (assignee_id, tenant_id);
CREATE INDEX request_tasks_created_by_tenant_idx ON request_tasks (created_by, tenant_id);
CREATE INDEX request_tasks_tenant_id_idx ON request_tasks (tenant_id);

ALTER TABLE request_tasks ENABLE ROW LEVEL SECURITY;
ALTER TABLE request_tasks FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON request_tasks
    USING (tenant_id = current_setting('app.tenant_id')::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id')::uuid);
CREATE POLICY service_account_visibility ON request_tasks AS RESTRICTIVE
    USING (request_is_visible(request_id))
    WITH CHECK (request_is_visible(request_id));
