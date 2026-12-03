CREATE TABLE request_assessments (
    request_id uuid PRIMARY KEY,
    tenant_id  uuid NOT NULL DEFAULT current_setting('app.tenant_id')::uuid REFERENCES tenants (id),
    impact     text NOT NULL,
    urgency    text NOT NULL,
    FOREIGN KEY (request_id, tenant_id) REFERENCES service_requests (id, tenant_id) ON DELETE CASCADE,
    CONSTRAINT request_assessments_impact_is_known CHECK (impact IN ('HIGH', 'MEDIUM', 'LOW')),
    CONSTRAINT request_assessments_urgency_is_known CHECK (urgency IN ('HIGH', 'MEDIUM', 'LOW'))
);

CREATE INDEX request_assessments_request_id_tenant_idx ON request_assessments (request_id, tenant_id);
CREATE INDEX request_assessments_tenant_id_idx ON request_assessments (tenant_id);

ALTER TABLE request_assessments ENABLE ROW LEVEL SECURITY;
ALTER TABLE request_assessments FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON request_assessments
    USING (tenant_id = current_setting('app.tenant_id')::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id')::uuid);
CREATE POLICY service_account_visibility ON request_assessments AS RESTRICTIVE
    USING (request_is_visible(request_id))
    WITH CHECK (request_is_visible(request_id));
