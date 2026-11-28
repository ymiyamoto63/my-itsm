INSERT INTO service_projects (key, name, description) VALUES
    ('IT', 'IT ヘルプデスク', 'PC、アカウント、ソフトウェアに関する依頼を受け付けます。'),
    ('GA', '総務', '備品や施設に関する依頼を受け付けます。')
ON CONFLICT (key) DO NOTHING;

INSERT INTO project_calendars (project_id, time_zone)
SELECT id, 'Asia/Tokyo' FROM service_projects WHERE key IN ('IT', 'GA')
ON CONFLICT (project_id) DO NOTHING;

INSERT INTO project_working_hours (project_id, day_of_week, start_time, end_time)
SELECT c.project_id, d.day_of_week, '09:00', '18:00'
FROM project_calendars c
JOIN service_projects p ON p.id = c.project_id AND p.key IN ('IT', 'GA')
CROSS JOIN (VALUES ('MONDAY'), ('TUESDAY'), ('WEDNESDAY'), ('THURSDAY'), ('FRIDAY')) AS d (day_of_week)
WHERE NOT EXISTS (SELECT 1 FROM project_working_hours existing WHERE existing.project_id = c.project_id);

INSERT INTO project_sla_goals (project_id, metric, priority, target_minutes)
SELECT p.id, g.metric, g.priority, g.target_minutes
FROM service_projects p
CROSS JOIN (VALUES
    ('FIRST_RESPONSE', 'HIGHEST', 30), ('FIRST_RESPONSE', 'HIGH', 60), ('FIRST_RESPONSE', 'MEDIUM', 240),
    ('FIRST_RESPONSE', 'LOW', 480), ('FIRST_RESPONSE', 'LOWEST', 960),
    ('RESOLUTION', 'HIGHEST', 240), ('RESOLUTION', 'HIGH', 480), ('RESOLUTION', 'MEDIUM', 960),
    ('RESOLUTION', 'LOW', 2400), ('RESOLUTION', 'LOWEST', 4800)
) AS g (metric, priority, target_minutes)
WHERE p.key IN ('IT', 'GA')
  AND NOT EXISTS (SELECT 1 FROM project_sla_goals existing WHERE existing.project_id = p.id);

INSERT INTO request_types (project_id, name, description, position)
SELECT p.id, t.name, t.description, t.position
FROM (VALUES
    ('IT', 'PC・ソフトウェアのトラブル', '動かない、遅い、エラーが出るといった問題を報告します。', 0),
    ('IT', 'アカウントの申請', '新しいアカウントや権限の追加を申請します。', 1),
    ('GA', '備品の購入', '業務で使う備品の購入を依頼します。', 0)
) AS t (project_key, name, description, position)
JOIN service_projects p ON p.key = t.project_key
ON CONFLICT (project_id, name) DO NOTHING;

INSERT INTO request_type_fields (request_type_id, label, kind, required, options, position)
SELECT rt.id, f.label, f.kind, f.required, f.options, f.position
FROM (VALUES
    ('IT', 'PC・ソフトウェアのトラブル', '発生しているアプリ', 'SHORT_TEXT', false, '{}'::text[], 0),
    ('IT', 'PC・ソフトウェアのトラブル', '影響の大きさ', 'SELECT', true, '{自分だけ,チーム全体,全社}'::text[], 1),
    ('IT', 'アカウントの申請', '対象のシステム', 'SELECT', true, '{メール,社内 Wiki,経費精算}'::text[], 0),
    ('IT', 'アカウントの申請', '申請の理由', 'LONG_TEXT', true, '{}'::text[], 1),
    ('GA', '備品の購入', '品名', 'SHORT_TEXT', true, '{}'::text[], 0),
    ('GA', '備品の購入', '数量', 'SHORT_TEXT', true, '{}'::text[], 1)
) AS f (project_key, type_name, label, kind, required, options, position)
JOIN service_projects p ON p.key = f.project_key
JOIN request_types rt ON rt.project_id = p.id AND rt.name = f.type_name
WHERE NOT EXISTS (SELECT 1 FROM request_type_fields existing WHERE existing.request_type_id = rt.id);

INSERT INTO project_email_channels (project_id, address, request_type_id)
SELECT p.id, 'it@support.my-jsm.example', rt.id
FROM service_projects p
JOIN request_types rt ON rt.project_id = p.id AND rt.name = 'PC・ソフトウェアのトラブル'
WHERE p.key = 'IT'
ON CONFLICT (project_id) DO NOTHING;
