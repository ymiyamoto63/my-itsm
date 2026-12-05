ALTER TABLE request_type_services ADD COLUMN option_id uuid REFERENCES service_options (id);

CREATE INDEX request_type_services_option ON request_type_services (option_id);
