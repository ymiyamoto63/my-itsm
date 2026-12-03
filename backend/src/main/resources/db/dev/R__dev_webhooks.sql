SELECT set_config('app.tenant_id', '00000000-0000-0000-0000-000000000001', true);
SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO request_webhooks (project_id, request_type_id, name, token_hash, reporter_id)
SELECT p.id, t.id, '監視ツール (開発用)', encode(sha256(convert_to('dev-monitoring-webhook', 'UTF8')), 'hex'), u.id
FROM service_projects p
JOIN request_types t ON t.project_id = p.id AND t.name = 'PC・ソフトウェアのトラブル'
JOIN users u ON u.email = 'admin@example.com'
WHERE p.key = 'IT'
ON CONFLICT (token_hash) DO NOTHING;
