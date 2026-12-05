SET LOCAL ROLE "${appDatabaseUser}";

UPDATE services s
SET help_desk_id = p.id
FROM (VALUES
    ('メール', 'IT'),
    ('VPN', 'IT'),
    ('社内ポータル', 'IT'),
    ('会議室の予約', 'GA')
) AS h (service_name, project_key)
JOIN service_projects p ON p.key = h.project_key
WHERE s.name = h.service_name AND s.help_desk_id IS NULL;

INSERT INTO contracts (service_id, company_id, starts_on, ends_on, plan_id)
SELECT s.id, c.id, x.starts_on, x.ends_on, p.id
FROM (VALUES
    ('メール', 'サンプル商事', DATE '2026-04-01', NULL::date, 'プレミアム'),
    ('社内ポータル', 'サンプル商事', DATE '2026-04-01', NULL::date, '標準'),
    ('社内ポータル', 'サンプル工業', DATE '2025-10-01', NULL::date, '標準'),
    ('会議室の予約', 'サンプル工業', DATE '2025-04-01', DATE '2026-03-31', '標準')
) AS x (service_name, company_name, starts_on, ends_on, plan_name)
JOIN services s ON s.name = x.service_name
JOIN service_plans p ON p.service_id = s.id AND p.name = x.plan_name
JOIN customer_companies c ON c.name = x.company_name
WHERE NOT EXISTS (
    SELECT 1 FROM contracts existing WHERE existing.service_id = s.id AND existing.company_id = c.id
);

INSERT INTO contracts (service_id, organization_id, starts_on, ends_on, plan_id)
SELECT s.id, o.id, x.starts_on, x.ends_on, p.id
FROM (VALUES
    ('VPN', 'サンプル商事 大阪支店', DATE '2026-04-01', DATE '2027-03-31')
) AS x (service_name, organization_name, starts_on, ends_on)
JOIN services s ON s.name = x.service_name
JOIN service_plans p ON p.service_id = s.id AND p.name = '標準'
JOIN organizations o ON o.name = x.organization_name
WHERE NOT EXISTS (
    SELECT 1 FROM contracts existing WHERE existing.service_id = s.id AND existing.organization_id = o.id
);

INSERT INTO contract_options (contract_id, option_id)
SELECT k.id, o.id
FROM contracts k
JOIN services s ON s.id = k.service_id AND s.name = 'メール'
JOIN customer_companies c ON c.id = k.company_id AND c.name = 'サンプル商事'
JOIN service_options o ON o.service_id = s.id AND o.name = '大容量の添付'
ON CONFLICT DO NOTHING;

INSERT INTO request_type_services (request_type_id, service_id, option_id)
SELECT t.id, s.id, o.id
FROM (VALUES
    ('IT', 'アカウントの申請', '社内ポータル', NULL),
    ('IT', 'メールの復元', 'メール', 'アーカイブ復元')
) AS x (project_key, type_name, service_name, option_name)
JOIN service_projects p ON p.key = x.project_key
JOIN request_types t ON t.project_id = p.id AND t.name = x.type_name
JOIN services s ON s.name = x.service_name
LEFT JOIN service_options o ON o.service_id = s.id AND o.name = x.option_name
ON CONFLICT (request_type_id) DO NOTHING;

INSERT INTO plan_sla_calendars (plan_id, around_the_clock)
SELECT p.id, true
FROM service_plans p
JOIN services s ON s.id = p.service_id AND s.name = 'メール'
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
JOIN services s ON s.name = 'メール'
JOIN service_plans p ON p.service_id = s.id AND p.name = 'プレミアム'
ON CONFLICT DO NOTHING;
