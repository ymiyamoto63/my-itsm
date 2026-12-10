SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO announcements (service_id, title, body, tone, starts_at, ends_at)
SELECT p.id, a.title, a.body, a.tone, a.starts_at, a.starts_at + interval '2 hours'
FROM services p
CROSS JOIN (VALUES
    ('夜間にネットワーク機器を更新します', E'22 時から 24 時まで、VPN が数分ずつ切れることがあります。', 'MAINTENANCE',
     date_trunc('day', now() AT TIME ZONE 'Asia/Tokyo') AT TIME ZONE 'Asia/Tokyo' + interval '2 days 22 hours')
) AS a (title, body, tone, starts_at)
WHERE p.key = 'NET'
  AND NOT EXISTS (SELECT 1 FROM announcements existing WHERE existing.title = a.title);

INSERT INTO announcements (service_id, title, body, tone, starts_at, ends_at)
SELECT p.id, 'サンプル工業 本社工場の回線を切り替えます',
       E'切り替えの間、本社工場からインターネットにつながりにくくなります。',
       'MAINTENANCE', date_trunc('day', now()) + interval '3 days 22 hours',
       date_trunc('day', now()) + interval '4 days'
FROM services p
WHERE p.key = 'NET'
  AND NOT EXISTS (
      SELECT 1 FROM announcements existing WHERE existing.title = 'サンプル工業 本社工場の回線を切り替えます');

INSERT INTO announcement_customers (announcement_id, organization_id)
SELECT a.id, o.id
FROM announcements a
JOIN organizations o ON o.name = 'サンプル工業'
WHERE a.title = 'サンプル工業 本社工場の回線を切り替えます'
ON CONFLICT DO NOTHING;

INSERT INTO announcements (service_id, title, body, tone, starts_at, ends_at)
SELECT p.id, 'VPN につながりにくくなっていました',
       E'VPN の装置の故障で、40 分ほどつながりにくくなっていました。装置を交換し、復旧しました。',
       'OUTAGE', date_trunc('hour', now()) - interval '3 days 2 hours',
       date_trunc('hour', now()) - interval '3 days 2 hours' + interval '40 minutes'
FROM services p
WHERE p.key = 'NET'
  AND NOT EXISTS (SELECT 1 FROM announcements existing WHERE existing.title = 'VPN につながりにくくなっていました');
