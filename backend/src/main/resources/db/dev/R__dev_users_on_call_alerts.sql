SELECT set_config('app.tenant_id', '00000000-0000-0000-0000-000000000001', true);
SELECT set_config('app.service_accounts', 'all', true);
SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO alert_integrations (id, project_id, name, target_service_account_id, token_hash)
SELECT '019acb00-0000-7000-8000-0000000a1e01', p.id, '監視ツールのアラート (開発用)',
       (SELECT id FROM service_accounts WHERE is_default),
       encode(sha256(convert_to('dev-monitoring-alerts', 'UTF8')), 'hex')
FROM service_projects p
WHERE p.key = 'IT'
ON CONFLICT DO NOTHING;

INSERT INTO alerts (id, service_account_id, project_id, integration_id, alias, message, description, priority, status, occurrences,
                    created_at, last_occurred_at, responder_id, acknowledged_by, acknowledged_at)
SELECT a.id::uuid, (SELECT id FROM service_accounts WHERE is_default), p.id, '019acb00-0000-7000-8000-0000000a1e01', a.alias, a.message, a.description, a.priority,
       a.status, a.occurrences, now() - a.age, now() - a.age / 4, u.id,
       CASE WHEN a.status = 'ACKNOWLEDGED' THEN u.id END,
       CASE WHEN a.status = 'ACKNOWLEDGED' THEN now() - a.age / 2 END
FROM service_projects p
JOIN users u ON u.email = 'agent@example.com'
JOIN (VALUES
        ('019acb00-0000-7000-8000-0000000a1e11', 'vpn-gw-01', 'VPN ゲートウェイの応答がない',
         'vpn-gw-01 への ping が 3 分間失敗しています。', 'HIGHEST', 'OPEN', 3, interval '20 minutes'),
        ('019acb00-0000-7000-8000-0000000a1e12', 'disk-file-01', 'ファイルサーバーの空きが 10% 未満',
         'file-01 の /srv の空きが 8% です。', 'MEDIUM', 'ACKNOWLEDGED', 1, interval '3 hours'))
    AS a (id, alias, message, description, priority, status, occurrences, age) ON true
WHERE p.key = 'IT'
ON CONFLICT DO NOTHING;

INSERT INTO escalation_steps (project_id, position, after_minutes, target)
SELECT p.id, s.position, s.after_minutes, s.target
FROM service_projects p
JOIN (VALUES (0, 15, 'NEXT_ON_CALL'), (1, 30, 'ADMINS')) AS s (position, after_minutes, target) ON true
WHERE p.key = 'IT'
ON CONFLICT DO NOTHING;
