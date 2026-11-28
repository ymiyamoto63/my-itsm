CREATE TABLE workflow_statuses (
    id         uuid    PRIMARY KEY DEFAULT uuidv7(),
    project_id uuid    NOT NULL REFERENCES service_projects (id) ON DELETE CASCADE,
    name       text    NOT NULL,
    category   text    NOT NULL,
    position   integer NOT NULL,
    initial    boolean NOT NULL DEFAULT false,
    CONSTRAINT workflow_statuses_category_is_known
        CHECK (category IN ('WAITING_FOR_SUPPORT', 'IN_PROGRESS', 'WAITING_FOR_CUSTOMER', 'RESOLVED', 'CLOSED')),
    CONSTRAINT workflow_statuses_initial_waits_for_support
        CHECK (NOT initial OR category = 'WAITING_FOR_SUPPORT')
);

CREATE UNIQUE INDEX workflow_statuses_id_project_key ON workflow_statuses (id, project_id);
CREATE UNIQUE INDEX workflow_statuses_name_key ON workflow_statuses (project_id, lower(name));
CREATE UNIQUE INDEX workflow_statuses_initial_key ON workflow_statuses (project_id) WHERE initial;

CREATE TABLE workflow_transitions (
    project_id     uuid NOT NULL,
    from_status_id uuid NOT NULL,
    to_status_id   uuid NOT NULL,
    PRIMARY KEY (from_status_id, to_status_id),
    FOREIGN KEY (from_status_id, project_id) REFERENCES workflow_statuses (id, project_id) ON DELETE CASCADE,
    FOREIGN KEY (to_status_id, project_id) REFERENCES workflow_statuses (id, project_id) ON DELETE CASCADE,
    CONSTRAINT workflow_transitions_move_somewhere CHECK (from_status_id <> to_status_id)
);

CREATE INDEX workflow_transitions_from ON workflow_transitions (from_status_id, project_id);
CREATE INDEX workflow_transitions_to ON workflow_transitions (to_status_id, project_id);
CREATE INDEX workflow_transitions_project ON workflow_transitions (project_id);

INSERT INTO workflow_statuses (project_id, name, category, position, initial)
SELECT p.id, s.name, s.category, s.position, s.category = 'WAITING_FOR_SUPPORT'
FROM service_projects p
CROSS JOIN (VALUES
    ('サポート待ち', 'WAITING_FOR_SUPPORT', 0),
    ('対応中', 'IN_PROGRESS', 1),
    ('お客様の返信待ち', 'WAITING_FOR_CUSTOMER', 2),
    ('解決済み', 'RESOLVED', 3),
    ('完了', 'CLOSED', 4)
) AS s (name, category, position);

INSERT INTO workflow_transitions (project_id, from_status_id, to_status_id)
SELECT f.project_id, f.id, t.id
FROM workflow_statuses f
JOIN workflow_statuses t ON t.project_id = f.project_id
JOIN (VALUES
    ('WAITING_FOR_SUPPORT', 'IN_PROGRESS'),
    ('WAITING_FOR_SUPPORT', 'WAITING_FOR_CUSTOMER'),
    ('WAITING_FOR_SUPPORT', 'RESOLVED'),
    ('IN_PROGRESS', 'WAITING_FOR_SUPPORT'),
    ('IN_PROGRESS', 'WAITING_FOR_CUSTOMER'),
    ('IN_PROGRESS', 'RESOLVED'),
    ('WAITING_FOR_CUSTOMER', 'IN_PROGRESS'),
    ('WAITING_FOR_CUSTOMER', 'RESOLVED'),
    ('RESOLVED', 'CLOSED'),
    ('RESOLVED', 'WAITING_FOR_SUPPORT')
) AS edge (from_category, to_category)
    ON edge.from_category = f.category AND edge.to_category = t.category;

ALTER TABLE service_requests ADD COLUMN status_id uuid;

UPDATE service_requests r
SET status_id = s.id
FROM workflow_statuses s
WHERE s.project_id = r.project_id AND s.category = r.status;

DROP INDEX service_requests_queue;

ALTER TABLE service_requests
    ALTER COLUMN status_id SET NOT NULL,
    DROP COLUMN status,
    ADD CONSTRAINT service_requests_status_in_same_project
        FOREIGN KEY (status_id, project_id) REFERENCES workflow_statuses (id, project_id);

CREATE INDEX service_requests_status ON service_requests (status_id, project_id, updated_at DESC);

ALTER TABLE request_activity
    ADD COLUMN from_name text,
    ADD COLUMN to_name   text;

UPDATE request_activity
SET from_name = CASE from_value
        WHEN 'WAITING_FOR_SUPPORT' THEN 'サポート待ち'
        WHEN 'IN_PROGRESS' THEN '対応中'
        WHEN 'WAITING_FOR_CUSTOMER' THEN 'お客様の返信待ち'
        WHEN 'RESOLVED' THEN '解決済み'
        WHEN 'CLOSED' THEN '完了'
    END,
    to_name = CASE to_value
        WHEN 'WAITING_FOR_SUPPORT' THEN 'サポート待ち'
        WHEN 'IN_PROGRESS' THEN '対応中'
        WHEN 'WAITING_FOR_CUSTOMER' THEN 'お客様の返信待ち'
        WHEN 'RESOLVED' THEN '解決済み'
        WHEN 'CLOSED' THEN '完了'
    END
WHERE kind = 'STATUS_CHANGED';

ALTER TABLE request_activity
    ADD CONSTRAINT request_activity_status_changes_have_names
        CHECK ((kind = 'STATUS_CHANGED') = (from_name IS NOT NULL AND to_name IS NOT NULL));
