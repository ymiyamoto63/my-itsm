SET LOCAL ROLE "${appDatabaseUser}";

UPDATE request_types rt
SET group_name = g.group_name
FROM (VALUES
    ('PC・ソフトウェアのトラブル', '困ったとき'),
    ('アカウントの申請', '申請')
) AS g (name, group_name)
JOIN service_projects p ON p.key = 'IT'
WHERE rt.project_id = p.id AND rt.name = g.name AND rt.group_name = '';
