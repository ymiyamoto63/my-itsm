SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO request_webhooks (service_id, request_type_id, name, token_hash, reporter_id)
SELECT p.id, t.id, '監視ツール (開発用)', encode(sha256(convert_to('dev-monitoring-webhook', 'UTF8')), 'hex'), u.id
FROM services p
JOIN request_types t ON t.service_id = p.id AND t.name = '通信の障害'
JOIN users u ON u.email = 'admin@example.com'
WHERE p.key = 'NET'
ON CONFLICT (token_hash) DO NOTHING;
