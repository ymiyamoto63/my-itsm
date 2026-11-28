ALTER TABLE workflow_statuses
    ADD COLUMN approved_status_id uuid,
    ADD COLUMN declined_status_id uuid,
    ADD CONSTRAINT workflow_statuses_approval_has_both_outcomes
        CHECK ((approved_status_id IS NULL) = (declined_status_id IS NULL)),
    ADD CONSTRAINT workflow_statuses_approval_moves_on
        CHECK (approved_status_id <> id AND declined_status_id <> id),
    ADD CONSTRAINT workflow_statuses_approved_in_same_project
        FOREIGN KEY (approved_status_id, project_id) REFERENCES workflow_statuses (id, project_id),
    ADD CONSTRAINT workflow_statuses_declined_in_same_project
        FOREIGN KEY (declined_status_id, project_id) REFERENCES workflow_statuses (id, project_id);

CREATE INDEX workflow_statuses_approved ON workflow_statuses (approved_status_id, project_id);
CREATE INDEX workflow_statuses_declined ON workflow_statuses (declined_status_id, project_id);

CREATE TABLE workflow_status_approvers (
    status_id uuid NOT NULL REFERENCES workflow_statuses (id) ON DELETE CASCADE,
    user_id   uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    PRIMARY KEY (status_id, user_id)
);

CREATE INDEX workflow_status_approvers_user ON workflow_status_approvers (user_id);

CREATE TABLE request_approvals (
    id                 uuid        PRIMARY KEY DEFAULT uuidv7(),
    request_id         uuid        NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    status_id          uuid        NOT NULL REFERENCES workflow_statuses (id) ON DELETE CASCADE,
    approved_status_id uuid        NOT NULL REFERENCES workflow_statuses (id) ON DELETE CASCADE,
    declined_status_id uuid        NOT NULL REFERENCES workflow_statuses (id) ON DELETE CASCADE,
    created_at         timestamptz NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX request_approvals_one_per_request ON request_approvals (request_id);
CREATE INDEX request_approvals_status ON request_approvals (status_id);
CREATE INDEX request_approvals_approved ON request_approvals (approved_status_id);
CREATE INDEX request_approvals_declined ON request_approvals (declined_status_id);

CREATE TABLE request_approval_approvers (
    approval_id uuid NOT NULL REFERENCES request_approvals (id) ON DELETE CASCADE,
    user_id     uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    PRIMARY KEY (approval_id, user_id)
);

CREATE INDEX request_approval_approvers_user ON request_approval_approvers (user_id);

ALTER TABLE request_activity
    DROP CONSTRAINT request_activity_kind_is_known,
    ADD CONSTRAINT request_activity_kind_is_known
        CHECK (kind IN ('STATUS_CHANGED', 'ASSIGNEE_CHANGED', 'PRIORITY_CHANGED', 'COMMENTED', 'APPROVAL_DECIDED')),
    DROP CONSTRAINT request_activity_values_fit_the_kind,
    ADD CONSTRAINT request_activity_values_fit_the_kind CHECK (
        CASE kind
            WHEN 'ASSIGNEE_CHANGED' THEN from_value IS NULL AND to_value IS NULL
                AND from_user_id IS DISTINCT FROM to_user_id
            WHEN 'COMMENTED' THEN from_value IS NULL AND to_value IS NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
            WHEN 'APPROVAL_DECIDED' THEN from_value IS NULL AND to_value IN ('APPROVED', 'DECLINED')
                AND from_user_id IS NULL AND to_user_id IS NULL
            ELSE from_value IS NOT NULL AND to_value IS NOT NULL
                AND from_user_id IS NULL AND to_user_id IS NULL
        END
    );
