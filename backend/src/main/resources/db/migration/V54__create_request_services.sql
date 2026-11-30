CREATE TABLE request_services (
    request_id uuid NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    service_id uuid NOT NULL REFERENCES services (id) ON DELETE CASCADE,
    PRIMARY KEY (request_id, service_id)
);

CREATE INDEX request_services_service_id_idx ON request_services (service_id);
