ALTER TABLE teams
    ADD COLUMN assignment text NOT NULL DEFAULT 'MANUAL'
        CONSTRAINT teams_assignment_is_known CHECK (assignment IN ('MANUAL', 'ROUND_ROBIN', 'FEWEST_OPEN')),
    ADD COLUMN last_assigned_id uuid REFERENCES users (id) ON DELETE SET NULL;

CREATE INDEX teams_last_assigned_id_idx ON teams (last_assigned_id);
