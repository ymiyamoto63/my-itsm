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

INSERT INTO contracts (service_id, company_id, starts_on, ends_on)
SELECT s.id, c.id, x.starts_on, x.ends_on
FROM (VALUES
    ('メール', 'サンプル商事', DATE '2026-04-01', NULL::date),
    ('社内ポータル', 'サンプル商事', DATE '2026-04-01', NULL::date),
    ('社内ポータル', 'サンプル工業', DATE '2025-10-01', NULL::date),
    ('会議室の予約', 'サンプル工業', DATE '2025-04-01', DATE '2026-03-31')
) AS x (service_name, company_name, starts_on, ends_on)
JOIN services s ON s.name = x.service_name
JOIN customer_companies c ON c.name = x.company_name
WHERE NOT EXISTS (
    SELECT 1 FROM contracts existing WHERE existing.service_id = s.id AND existing.company_id = c.id
);

INSERT INTO contracts (service_id, organization_id, starts_on, ends_on)
SELECT s.id, o.id, x.starts_on, x.ends_on
FROM (VALUES
    ('VPN', 'サンプル商事 大阪支店', DATE '2026-04-01', DATE '2027-03-31')
) AS x (service_name, organization_name, starts_on, ends_on)
JOIN services s ON s.name = x.service_name
JOIN organizations o ON o.name = x.organization_name
WHERE NOT EXISTS (
    SELECT 1 FROM contracts existing WHERE existing.service_id = s.id AND existing.organization_id = o.id
);

INSERT INTO request_type_services (request_type_id, service_id)
SELECT t.id, s.id
FROM (VALUES
    ('IT', 'アカウントの申請', '社内ポータル')
) AS x (project_key, type_name, service_name)
JOIN service_projects p ON p.key = x.project_key
JOIN request_types t ON t.project_id = p.id AND t.name = x.type_name
JOIN services s ON s.name = x.service_name
ON CONFLICT (request_type_id) DO NOTHING;
