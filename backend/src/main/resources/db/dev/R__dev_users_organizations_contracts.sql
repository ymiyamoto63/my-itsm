SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO contracts (service_id, company_id, starts_on, ends_on, plan_id)
SELECT s.id, c.id, x.starts_on, x.ends_on, p.id
FROM (VALUES
    ('CLD', 'サンプル商事', DATE '2026-04-01', NULL::date, 'プレミアム'),
    ('NET', 'サンプル商事', DATE '2026-04-01', NULL::date, '標準'),
    ('NET', 'サンプル工業', DATE '2025-10-01', NULL::date, '標準'),
    ('SEC', 'サンプル工業', DATE '2025-04-01', DATE '2026-03-31', '標準')
) AS x (support_desk_key, company_name, starts_on, ends_on, plan_name)
JOIN support_desks s ON s.key = x.support_desk_key
JOIN service_plans p ON p.service_id = s.id AND p.name = x.plan_name
JOIN customer_companies c ON c.name = x.company_name
WHERE NOT EXISTS (
    SELECT 1 FROM contracts existing WHERE existing.service_id = s.id AND existing.company_id = c.id
);

INSERT INTO contracts (service_id, organization_id, starts_on, ends_on, plan_id)
SELECT s.id, o.id, x.starts_on, x.ends_on, p.id
FROM (VALUES
    ('NET', 'サンプル商事 大阪支店', DATE '2026-04-01', DATE '2027-03-31')
) AS x (support_desk_key, organization_name, starts_on, ends_on)
JOIN support_desks s ON s.key = x.support_desk_key
JOIN service_plans p ON p.service_id = s.id AND p.name = '標準'
JOIN organizations o ON o.name = x.organization_name
WHERE NOT EXISTS (
    SELECT 1 FROM contracts existing WHERE existing.service_id = s.id AND existing.organization_id = o.id
);

INSERT INTO contract_options (contract_id, option_id)
SELECT k.id, o.id
FROM contracts k
JOIN support_desks s ON s.id = k.service_id AND s.key = 'CLD'
JOIN customer_companies c ON c.id = k.company_id AND c.name = 'サンプル商事'
JOIN service_options o ON o.service_id = s.id AND o.name = '追加のストレージ'
ON CONFLICT DO NOTHING;

INSERT INTO request_type_options (request_type_id, option_id)
SELECT t.id, o.id
FROM support_desks p
JOIN request_types t ON t.support_desk_id = p.id AND t.name = 'バックアップからの復元'
JOIN service_options o ON o.service_id = p.id AND o.name = '長期バックアップ'
WHERE p.key = 'CLD'
ON CONFLICT (request_type_id) DO NOTHING;

INSERT INTO plan_sla_calendars (plan_id, around_the_clock)
SELECT p.id, true
FROM service_plans p
JOIN support_desks s ON s.id = p.service_id AND s.key = 'CLD'
WHERE p.name = 'プレミアム'
ON CONFLICT (plan_id) DO NOTHING;

INSERT INTO plan_sla_goals (plan_id, metric, priority, target_minutes)
SELECT p.id, x.metric, x.priority, x.target_minutes
FROM (VALUES
    ('FIRST_RESPONSE', 'HIGHEST', 15),
    ('FIRST_RESPONSE', 'HIGH', 30),
    ('RESOLUTION', 'HIGHEST', 120),
    ('RESOLUTION', 'HIGH', 240)
) AS x (metric, priority, target_minutes)
JOIN support_desks s ON s.key = 'CLD'
JOIN service_plans p ON p.service_id = s.id AND p.name = 'プレミアム'
ON CONFLICT DO NOTHING;
