SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO service_files (id, service_id, title, kind, file_name, content_type, size, content, audience, state,
                           uploader_id)
SELECT f.id, s.id, f.title, f.kind, f.file_name, 'text/plain', octet_length(convert_to(f.body, 'UTF8')),
       convert_to(f.body, 'UTF8'), f.audience, 'PUBLISHED', u.id
FROM (VALUES
    ('7b3f2a10-5c1d-4e8a-9f00-000000000001'::uuid, 'VPN クライアントの設定例', 'MANUAL', 'vpn-client-settings.txt',
     'CUSTOMERS', E'接続先: vpn.example.com\nプロトコル: IKEv2\n認証: 証明書\n'),
    ('7b3f2a10-5c1d-4e8a-9f00-000000000003'::uuid, '11 月の運用報告', 'MONTHLY_REPORT', 'operations-2026-11.txt',
     'STAFF', E'障害 2 件 (いずれも 4 時間以内に復旧)\n変更 5 件\n')
) AS f (id, title, kind, file_name, audience, body)
JOIN services s ON s.key = 'NET'
JOIN users u ON u.email = 'agent@example.com'
ON CONFLICT DO NOTHING;

INSERT INTO service_file_customers (file_id, company_id)
SELECT '7b3f2a10-5c1d-4e8a-9f00-000000000001'::uuid, c.id
FROM customer_companies c
WHERE c.name = 'サンプル商事'
ON CONFLICT DO NOTHING;

INSERT INTO service_files (id, service_id, title, file_name, content_type, size, content, audience, state, uploader_id,
                           expires_at)
SELECT '7b3f2a10-5c1d-4e8a-9f00-000000000002'::uuid, s.id, '昨年度の作業計画', 'plan-last-year.txt', 'text/plain',
       octet_length(convert_to(E'2025 年度の作業計画\n', 'UTF8')), convert_to(E'2025 年度の作業計画\n', 'UTF8'),
       'STAFF', 'PUBLISHED', u.id, now() - interval '400 days'
FROM services s
JOIN users u ON u.email = 'agent@example.com'
WHERE s.key = 'NET'
ON CONFLICT DO NOTHING;
