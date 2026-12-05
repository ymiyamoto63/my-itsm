ALTER TABLE request_links
    DROP CONSTRAINT request_links_kind_is_known,
    ADD CONSTRAINT request_links_kind_is_known
        CHECK (kind IN ('RELATES', 'DUPLICATES', 'BLOCKS', 'CAUSED_BY', 'FIXED_BY'));

INSERT INTO request_links (from_id, to_id, kind)
SELECT id, problem_id, 'CAUSED_BY' FROM service_requests WHERE problem_id IS NOT NULL
ON CONFLICT DO NOTHING;

INSERT INTO request_links (from_id, to_id, kind)
SELECT request_id, fix_change_id, 'FIXED_BY' FROM problem_records WHERE fix_change_id IS NOT NULL
ON CONFLICT DO NOTHING;

CREATE UNIQUE INDEX request_links_one_cause ON request_links (from_id) WHERE kind = 'CAUSED_BY';

CREATE UNIQUE INDEX request_links_one_fix ON request_links (from_id) WHERE kind = 'FIXED_BY';

ALTER TABLE service_requests DROP COLUMN problem_id;

ALTER TABLE problem_records DROP COLUMN fix_change_id;

DELETE FROM request_activity WHERE kind = 'PROBLEM_LINKED';

ALTER TABLE request_activity
    DROP CONSTRAINT request_activity_kind_is_known,
    ADD CONSTRAINT request_activity_kind_is_known
        CHECK (kind IN ('STATUS_CHANGED', 'ASSIGNEE_CHANGED', 'PRIORITY_CHANGED', 'COMMENTED', 'APPROVAL_DECIDED',
                        'CHANGE_PLANNED', 'LABELS_CHANGED', 'TEAM_CHANGED', 'MOVED'));

ALTER TABLE request_activity
    DROP CONSTRAINT request_activity_values_fit_the_kind,
    ADD CONSTRAINT request_activity_values_fit_the_kind CHECK (
        CASE kind
            WHEN 'ASSIGNEE_CHANGED' THEN from_value IS NULL AND to_value IS NULL
                AND from_user_id IS DISTINCT FROM to_user_id
            WHEN 'COMMENTED' THEN from_value IS NULL AND to_value IS NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'APPROVAL_DECIDED' THEN from_value IS NULL AND to_value IN ('APPROVED', 'DECLINED')
                AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'CHANGE_PLANNED' THEN from_value IS NULL AND to_value IN ('LOW', 'MEDIUM', 'HIGH')
                AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'LABELS_CHANGED' THEN from_value IS NOT NULL AND to_value IS NOT NULL
                AND from_value <> to_value AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'TEAM_CHANGED' THEN from_value IS NULL AND to_value IS NULL
                AND from_name IS DISTINCT FROM to_name AND from_user_id IS NULL AND to_user_id IS NULL
            ELSE from_value IS NOT NULL AND to_value IS NOT NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
        END
    );
