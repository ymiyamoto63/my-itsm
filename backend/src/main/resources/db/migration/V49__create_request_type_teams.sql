CREATE TABLE request_type_teams (
    request_type_id uuid PRIMARY KEY REFERENCES request_types (id) ON DELETE CASCADE,
    team_id         uuid NOT NULL REFERENCES teams (id) ON DELETE CASCADE
);

CREATE INDEX request_type_teams_team_id_idx ON request_type_teams (team_id);
