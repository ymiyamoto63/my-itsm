ALTER TABLE teams ADD COLUMN digest_address text;
ALTER TABLE teams ADD CONSTRAINT teams_digest_address_fits CHECK (char_length(digest_address) BETWEEN 3 AND 254);

CREATE TABLE staff_digests (
    user_id uuid PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    send_at time NOT NULL,
    assigned boolean NOT NULL,
    team_unassigned boolean NOT NULL,
    sla boolean NOT NULL,
    sent_on date,
    CONSTRAINT staff_digests_have_a_section CHECK (assigned OR team_unassigned OR sla)
);

CREATE TABLE team_digests (
    team_id uuid PRIMARY KEY REFERENCES teams (id) ON DELETE CASCADE,
    sent_on date NOT NULL
);
