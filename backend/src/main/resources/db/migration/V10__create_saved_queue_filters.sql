CREATE TABLE saved_queue_filters (
    id                  uuid        PRIMARY KEY DEFAULT uuidv7(),
    owner_id            uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name                text        NOT NULL,
    shared              boolean     NOT NULL,
    project_keys        text[]      NOT NULL,
    request_type_ids    uuid[]      NOT NULL,
    statuses            text[]      NOT NULL,
    priorities          text[]      NOT NULL,
    assignee_me         boolean     NOT NULL,
    assignee_unassigned boolean     NOT NULL,
    assignee_ids        uuid[]      NOT NULL,
    sla                 text        NOT NULL,
    created_at          timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT saved_queue_filters_statuses_is_known CHECK (statuses <@ ARRAY[
        'WAITING_FOR_SUPPORT', 'IN_PROGRESS', 'WAITING_FOR_CUSTOMER', 'RESOLVED', 'CLOSED']::text[]),
    CONSTRAINT saved_queue_filters_priorities_is_known CHECK (priorities <@ ARRAY[
        'HIGHEST', 'HIGH', 'MEDIUM', 'LOW', 'LOWEST']::text[]),
    CONSTRAINT saved_queue_filters_sla_is_known CHECK (sla IN ('ANY', 'AT_RISK', 'BREACHED'))
);

CREATE UNIQUE INDEX saved_queue_filters_owner_name_key ON saved_queue_filters (owner_id, name);
