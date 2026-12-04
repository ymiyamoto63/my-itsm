ALTER TABLE service_requests
    ADD COLUMN shared_with_company uuid REFERENCES customer_companies (id) ON DELETE SET NULL,
    ADD CONSTRAINT service_requests_shared_with_one CHECK (num_nonnulls(shared_with, shared_with_company) <= 1);

CREATE INDEX service_requests_shared_with_company ON service_requests (shared_with_company);
