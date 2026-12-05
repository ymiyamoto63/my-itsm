SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO announcements (support_desk_id, title, body, tone, starts_at)
SELECT p.id, a.title, a.body, a.tone, a.starts_at
FROM support_desks p
CROSS JOIN (VALUES
    ('土曜日の夜にネットワーク機器を更新します', E'土曜日の 22 時から 24 時まで、VPN が数分ずつ切れることがあります。', 'MAINTENANCE', timestamptz '2026-01-01 00:00+09')
) AS a (title, body, tone, starts_at)
WHERE p.key = 'NET'
  AND NOT EXISTS (SELECT 1 FROM announcements existing WHERE existing.title = a.title);
