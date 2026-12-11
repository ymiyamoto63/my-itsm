CREATE TABLE request_sla_results (
    request_id           uuid    NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    metric_id            uuid    NOT NULL,
    metric_name          text    NOT NULL,
    goal_minutes         integer NOT NULL CONSTRAINT request_sla_results_goal_fits CHECK (goal_minutes BETWEEN 1 AND 60000),
    elapsed_microseconds bigint  NOT NULL CONSTRAINT request_sla_results_elapsed_fits CHECK (elapsed_microseconds >= 0),
    PRIMARY KEY (request_id, metric_id)
);
