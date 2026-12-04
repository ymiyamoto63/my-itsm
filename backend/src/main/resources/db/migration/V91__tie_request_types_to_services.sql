CREATE TABLE request_type_services (
    request_type_id uuid PRIMARY KEY REFERENCES request_types (id) ON DELETE CASCADE,
    service_id uuid NOT NULL REFERENCES services (id) ON DELETE CASCADE
);

CREATE INDEX request_type_services_service ON request_type_services (service_id);

CREATE TABLE request_intake_services (
    request_id uuid PRIMARY KEY REFERENCES service_requests (id) ON DELETE CASCADE,
    service_id uuid NOT NULL REFERENCES services (id) ON DELETE CASCADE
);

CREATE INDEX request_intake_services_service ON request_intake_services (service_id);
