ALTER TABLE request_types
    ADD COLUMN work_category text NOT NULL DEFAULT 'SERVICE_REQUEST',
    ADD CONSTRAINT request_types_work_category_is_known
        CHECK (work_category IN ('SERVICE_REQUEST', 'INCIDENT', 'PROBLEM', 'CHANGE'));

ALTER TABLE service_requests
    ADD COLUMN work_category text NOT NULL DEFAULT 'SERVICE_REQUEST',
    ADD COLUMN problem_id uuid REFERENCES service_requests (id) ON DELETE SET NULL,
    ADD CONSTRAINT service_requests_work_category_is_known
        CHECK (work_category IN ('SERVICE_REQUEST', 'INCIDENT', 'PROBLEM', 'CHANGE')),
    ADD CONSTRAINT service_requests_only_incidents_have_a_problem
        CHECK (problem_id IS NULL OR (work_category = 'INCIDENT' AND problem_id <> id));

UPDATE service_requests r
SET work_category = t.work_category
FROM request_types t
WHERE t.id = r.request_type_id;

CREATE INDEX service_requests_problem ON service_requests (problem_id);

ALTER TABLE saved_queue_filters
    ADD COLUMN work_categories text[] NOT NULL DEFAULT '{}',
    ADD CONSTRAINT saved_queue_filters_work_categories_is_known CHECK (work_categories <@ ARRAY[
        'SERVICE_REQUEST', 'INCIDENT', 'PROBLEM', 'CHANGE']::text[]);

ALTER TABLE request_activity
    DROP CONSTRAINT request_activity_kind_is_known,
    ADD CONSTRAINT request_activity_kind_is_known
        CHECK (kind IN ('STATUS_CHANGED', 'ASSIGNEE_CHANGED', 'PRIORITY_CHANGED', 'COMMENTED', 'APPROVAL_DECIDED',
                        'PROBLEM_LINKED')),
    DROP CONSTRAINT request_activity_values_fit_the_kind,
    ADD CONSTRAINT request_activity_values_fit_the_kind CHECK (
        CASE kind
            WHEN 'ASSIGNEE_CHANGED' THEN from_value IS NULL AND to_value IS NULL
                AND from_user_id IS DISTINCT FROM to_user_id
            WHEN 'COMMENTED' THEN from_value IS NULL AND to_value IS NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'APPROVAL_DECIDED' THEN from_value IS NULL AND to_value IN ('APPROVED', 'DECLINED')
                AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'PROBLEM_LINKED' THEN from_value IS DISTINCT FROM to_value
                AND from_user_id IS NULL AND to_user_id IS NULL
            ELSE from_value IS NOT NULL AND to_value IS NOT NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
        END
    );
