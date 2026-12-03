DROP INDEX assets_type_name_key;
CREATE UNIQUE INDEX assets_type_name_key ON assets (type_id, service_account_id, lower(name));
