CREATE TABLE request_articles (
    article_id uuid PRIMARY KEY,
    tenant_id  uuid NOT NULL DEFAULT current_setting('app.tenant_id')::uuid REFERENCES tenants (id),
    request_id uuid NOT NULL,
    FOREIGN KEY (article_id, tenant_id) REFERENCES articles (id, tenant_id) ON DELETE CASCADE,
    FOREIGN KEY (request_id, tenant_id) REFERENCES service_requests (id, tenant_id) ON DELETE CASCADE
);

CREATE INDEX request_articles_article_id_tenant_idx ON request_articles (article_id, tenant_id);
CREATE INDEX request_articles_request_id_tenant_idx ON request_articles (request_id, tenant_id);
CREATE INDEX request_articles_tenant_id_idx ON request_articles (tenant_id);

ALTER TABLE request_articles ENABLE ROW LEVEL SECURITY;
ALTER TABLE request_articles FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON request_articles
    USING (tenant_id = current_setting('app.tenant_id')::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id')::uuid);
CREATE POLICY service_account_visibility ON request_articles AS RESTRICTIVE
    USING (request_is_visible(request_id))
    WITH CHECK (request_is_visible(request_id));
