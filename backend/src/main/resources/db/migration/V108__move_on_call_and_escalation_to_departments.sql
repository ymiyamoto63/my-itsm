CREATE TEMP TABLE chosen_rotations ON COMMIT DROP AS
SELECT DISTINCT ON (s.department_id) s.department_id, s.id AS service_id
FROM on_call_rotations r
JOIN services s ON s.id = r.service_id
ORDER BY s.department_id, s.key;

CREATE TEMP TABLE moved_rotations ON COMMIT DROP AS
SELECT c.department_id, r.first_handoff, r.shift_days
FROM on_call_rotations r JOIN chosen_rotations c ON c.service_id = r.service_id;

CREATE TEMP TABLE moved_members ON COMMIT DROP AS
SELECT c.department_id, m.position, m.user_id
FROM on_call_members m JOIN chosen_rotations c ON c.service_id = m.service_id;

CREATE TEMP TABLE moved_overrides ON COMMIT DROP AS
SELECT o.id, c.department_id, o.user_id, o.starts_at, o.ends_at
FROM on_call_overrides o JOIN chosen_rotations c ON c.service_id = o.service_id;

CREATE TEMP TABLE chosen_escalations ON COMMIT DROP AS
SELECT DISTINCT ON (s.department_id) s.department_id, s.id AS service_id
FROM escalation_steps e
JOIN services s ON s.id = e.service_id
ORDER BY s.department_id, s.key;

CREATE TEMP TABLE moved_steps ON COMMIT DROP AS
SELECT c.department_id, e.position, e.after_minutes, e.target, e.user_id
FROM escalation_steps e JOIN chosen_escalations c ON c.service_id = e.service_id;

DROP TABLE on_call_overrides;
DROP TABLE on_call_members;
DROP TABLE on_call_rotations;
DROP TABLE escalation_steps;

CREATE TABLE on_call_rotations (
    department_id uuid      PRIMARY KEY REFERENCES departments (id) ON DELETE CASCADE,
    first_handoff timestamp NOT NULL,
    shift_days    int       NOT NULL CHECK (shift_days BETWEEN 1 AND 28)
);

CREATE TABLE on_call_members (
    department_id uuid NOT NULL REFERENCES on_call_rotations (department_id) ON DELETE CASCADE,
    position      int  NOT NULL CHECK (position >= 0),
    user_id       uuid NOT NULL REFERENCES users (id),
    PRIMARY KEY (department_id, position),
    UNIQUE (department_id, user_id)
);

CREATE INDEX on_call_members_user_id_idx ON on_call_members (user_id);

CREATE TABLE on_call_overrides (
    id            uuid        PRIMARY KEY DEFAULT uuidv7(),
    department_id uuid        NOT NULL REFERENCES on_call_rotations (department_id) ON DELETE CASCADE,
    user_id       uuid        NOT NULL REFERENCES users (id),
    starts_at     timestamptz NOT NULL,
    ends_at       timestamptz NOT NULL,
    CHECK (ends_at > starts_at)
);

CREATE INDEX on_call_overrides_department_id_idx ON on_call_overrides (department_id);
CREATE INDEX on_call_overrides_user_id_idx ON on_call_overrides (user_id);

CREATE TABLE escalation_steps (
    department_id uuid NOT NULL REFERENCES departments (id) ON DELETE CASCADE,
    position      int  NOT NULL CHECK (position >= 0),
    after_minutes int  NOT NULL CHECK (after_minutes BETWEEN 1 AND 1440),
    target        text NOT NULL,
    user_id       uuid REFERENCES users (id),
    PRIMARY KEY (department_id, position),
    CONSTRAINT escalation_steps_target_is_known CHECK (target IN ('NEXT_ON_CALL', 'ADMINS', 'USER')),
    CHECK ((target = 'USER') = (user_id IS NOT NULL))
);

CREATE INDEX escalation_steps_user_id_idx ON escalation_steps (user_id);

INSERT INTO on_call_rotations (department_id, first_handoff, shift_days)
SELECT department_id, first_handoff, shift_days FROM moved_rotations;

INSERT INTO on_call_members (department_id, position, user_id)
SELECT department_id, position, user_id FROM moved_members;

INSERT INTO on_call_overrides (id, department_id, user_id, starts_at, ends_at)
SELECT id, department_id, user_id, starts_at, ends_at FROM moved_overrides;

INSERT INTO escalation_steps (department_id, position, after_minutes, target, user_id)
SELECT department_id, position, after_minutes, target, user_id FROM moved_steps;
