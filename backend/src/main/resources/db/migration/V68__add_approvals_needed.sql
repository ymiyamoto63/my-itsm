ALTER TABLE workflow_statuses
    ADD COLUMN approvals_needed integer NOT NULL DEFAULT 1,
    ADD CONSTRAINT workflow_statuses_approvals_needed_in_range CHECK (approvals_needed BETWEEN 1 AND 10);

ALTER TABLE request_approvals
    ADD COLUMN approvals_needed integer NOT NULL DEFAULT 1,
    ADD CONSTRAINT request_approvals_approvals_needed_in_range CHECK (approvals_needed BETWEEN 1 AND 10);

ALTER TABLE request_approval_approvers
    ADD COLUMN approved_at timestamptz;
