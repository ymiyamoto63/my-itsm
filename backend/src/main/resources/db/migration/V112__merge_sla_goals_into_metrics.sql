UPDATE sla_metrics SET name = left(name, 45) || ' (独自)'
WHERE name IN ('初回応答', '解決');

UPDATE plan_sla_metric_goals SET metric_name = left(metric_name, 45) || ' (独自)'
WHERE metric_name IN ('初回応答', '解決');

UPDATE sla_metrics SET position = position + 2;

INSERT INTO sla_metrics (service_id, name, starts_on, stops_on, paused_in, position)
SELECT s.id, m.name, 'REQUEST_CREATED', m.stops_on, m.paused_in, m.position
FROM services s
CROSS JOIN (VALUES
    ('初回応答', 'FIRST_REPLY', ARRAY[]::text[], 0),
    ('解決', 'RESOLVED', ARRAY['WAITING_FOR_CUSTOMER'], 1)
) AS m (name, stops_on, paused_in, position);

CREATE TEMPORARY TABLE built_in_metrics ON COMMIT DROP AS
SELECT m.id, m.service_id, CASE m.name WHEN '初回応答' THEN 'FIRST_RESPONSE' ELSE 'RESOLUTION' END AS metric
FROM sla_metrics m
WHERE m.name IN ('初回応答', '解決');

INSERT INTO sla_metric_goals (metric_id, priority, target_minutes)
SELECT b.id, g.priority, g.target_minutes
FROM service_sla_goals g
JOIN built_in_metrics b ON b.service_id = g.service_id AND b.metric = g.metric;

ALTER TABLE request_type_sla_goals ADD COLUMN metric_id uuid REFERENCES sla_metrics (id) ON DELETE CASCADE;

UPDATE request_type_sla_goals g
SET metric_id = b.id
FROM request_types t, built_in_metrics b
WHERE t.id = g.request_type_id AND b.service_id = t.service_id AND b.metric = g.metric;

ALTER TABLE request_type_sla_goals
    DROP CONSTRAINT request_type_sla_goals_pkey,
    DROP COLUMN metric,
    ALTER COLUMN metric_id SET NOT NULL,
    ADD PRIMARY KEY (request_type_id, metric_id, priority);

CREATE INDEX request_type_sla_goals_metric_id_idx ON request_type_sla_goals (metric_id);

ALTER TABLE plan_sla_goals ADD COLUMN metric_id uuid REFERENCES sla_metrics (id) ON DELETE CASCADE;

UPDATE plan_sla_goals g
SET metric_id = b.id
FROM service_plans p, built_in_metrics b
WHERE p.id = g.plan_id AND b.service_id = p.service_id AND b.metric = g.metric;

ALTER TABLE plan_sla_goals
    DROP CONSTRAINT plan_sla_goals_pkey,
    DROP COLUMN metric,
    ALTER COLUMN metric_id SET NOT NULL,
    ADD PRIMARY KEY (plan_id, metric_id, priority);

INSERT INTO plan_sla_goals (plan_id, metric_id, priority, target_minutes)
SELECT g.plan_id, m.id, g.priority, g.target_minutes
FROM plan_sla_metric_goals g
JOIN service_plans p ON p.id = g.plan_id
JOIN sla_metrics m ON m.service_id = p.service_id AND m.name = g.metric_name
ON CONFLICT DO NOTHING;

CREATE INDEX plan_sla_goals_metric_id_idx ON plan_sla_goals (metric_id);

DROP TABLE plan_sla_metric_goals;
DROP TABLE service_sla_goals;
