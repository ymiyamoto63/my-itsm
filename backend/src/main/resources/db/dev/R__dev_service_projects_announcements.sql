SELECT set_config('app.tenant_id', '00000000-0000-0000-0000-000000000001', true);
SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO announcements (project_id, title, body, tone, starts_at)
SELECT p.id, a.title, a.body, a.tone, a.starts_at
FROM service_projects p
CROSS JOIN (VALUES
    ('土曜日の夜にメールの設定を変更します', E'土曜日の 22 時から 24 時まで、メールの送受信が遅れることがあります。', 'MAINTENANCE', timestamptz '2026-01-01 00:00+09')
) AS a (title, body, tone, starts_at)
WHERE p.key = 'IT'
  AND NOT EXISTS (SELECT 1 FROM announcements existing WHERE existing.title = a.title);
