ALTER TABLE contracts ADD COLUMN plan_id uuid REFERENCES service_plans (id);

UPDATE contracts c
SET plan_id = (
    SELECT p.id FROM service_plans p WHERE p.service_id = c.service_id ORDER BY p.position LIMIT 1
);

ALTER TABLE contracts ALTER COLUMN plan_id SET NOT NULL;

CREATE INDEX contracts_plan ON contracts (plan_id);

CREATE TABLE contract_options (
    contract_id uuid NOT NULL REFERENCES contracts (id) ON DELETE CASCADE,
    option_id   uuid NOT NULL REFERENCES service_options (id),
    PRIMARY KEY (contract_id, option_id)
);

CREATE INDEX contract_options_option ON contract_options (option_id);
