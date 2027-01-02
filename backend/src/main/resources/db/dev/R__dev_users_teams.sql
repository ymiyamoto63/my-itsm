SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO teams (department_id, name, assignment)
SELECT d.id, t.name, t.assignment
FROM departments d
CROSS JOIN (VALUES ('回線', 'ROUND_ROBIN'), ('アカウント', 'MANUAL')) AS t (name, assignment)
WHERE d.name = 'ネットワーク部'
ON CONFLICT (department_id, name) DO NOTHING;

-- why: 作り直さない DB (デモ環境など) に残る、2026-12 の整理の前のチームのメンバーを外す
DELETE FROM team_members m
USING users u
WHERE u.id = m.user_id AND u.email IN ('agent@example.com', 'cloud@example.com', 'security@example.com');

INSERT INTO team_members (team_id, user_id)
SELECT t.id, u.id
FROM teams t
JOIN departments d ON d.id = t.department_id
JOIN users u ON u.email = 'network.lead@example.com'
WHERE d.name = 'ネットワーク部' AND t.name = '回線'
ON CONFLICT DO NOTHING;

INSERT INTO automation_rules (service_id, name, enabled, fires_on, conditions, actions)
SELECT p.id, '監視アカウントの申請はアカウントのチームへ', true, 'REQUEST_CREATED',
       jsonb_build_object('requestTypes', jsonb_build_array(rt.id), 'priorities', '[]'::jsonb, 'statuses', '[]'::jsonb,
                          'workCategories', '[]'::jsonb, 'labels', '[]'::jsonb, 'assignee', 'ANY'),
       jsonb_build_array(jsonb_build_object('type', 'HAND_OVER', 'team', t.id))
FROM request_types rt
JOIN services p ON p.id = rt.service_id
JOIN teams t ON t.department_id = p.department_id AND t.name = 'アカウント'
WHERE p.key = 'NET' AND rt.name = '監視アカウントの申請'
  AND NOT EXISTS (
      SELECT 1 FROM automation_rules r
      WHERE r.service_id = p.id AND r.name = '監視アカウントの申請はアカウントのチームへ');
