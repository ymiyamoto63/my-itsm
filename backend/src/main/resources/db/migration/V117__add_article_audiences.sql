ALTER TABLE articles
    ADD COLUMN audience text NOT NULL DEFAULT 'CONTRACTED',
    ADD CONSTRAINT articles_audience_is_known CHECK (audience IN ('PUBLIC', 'CONTRACTED', 'CUSTOMERS', 'STAFF'));

CREATE TABLE article_customers (
    article_id      uuid NOT NULL REFERENCES articles (id) ON DELETE CASCADE,
    company_id      uuid REFERENCES customer_companies (id) ON DELETE CASCADE,
    organization_id uuid REFERENCES organizations (id) ON DELETE CASCADE,
    CONSTRAINT article_customers_customer_is_one CHECK (num_nonnulls(company_id, organization_id) = 1)
);

CREATE UNIQUE INDEX article_customers_key
    ON article_customers (article_id, COALESCE(company_id, organization_id));
CREATE INDEX article_customers_company ON article_customers (company_id);
CREATE INDEX article_customers_organization ON article_customers (organization_id);
