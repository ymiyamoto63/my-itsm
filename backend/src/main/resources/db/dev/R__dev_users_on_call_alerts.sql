SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO alert_integrations (id, support_desk_id, name, token_hash)
SELECT '019acb00-0000-7000-8000-0000000a1e01', p.id, '監視ツールのアラート (開発用)',
       encode(sha256(convert_to('dev-monitoring-alerts', 'UTF8')), 'hex')
FROM support_desks p
WHERE p.key = 'NET'
ON CONFLICT DO NOTHING;

INSERT INTO alerts (id, support_desk_id, integration_id, alias, message, description, priority, status, occurrences,
                    created_at, last_occurred_at, responder_id, acknowledged_by, acknowledged_at)
SELECT a.id::uuid, p.id, '019acb00-0000-7000-8000-0000000a1e01', a.alias, a.message, a.description, a.priority,
       a.status, a.occurrences, now() - a.age, now() - a.age / 4, u.id,
       CASE WHEN a.status = 'ACKNOWLEDGED' THEN u.id END,
       CASE WHEN a.status = 'ACKNOWLEDGED' THEN now() - a.age / 2 END
FROM support_desks p
JOIN users u ON u.email = 'agent@example.com'
JOIN (VALUES
        ('019acb00-0000-7000-8000-0000000a1e11', 'vpn-gw-01', 'VPN ゲートウェイの応答がない',
         'vpn-gw-01 への ping が 3 分間失敗しています。', 'HIGHEST', 'OPEN', 3, interval '20 minutes'),
        ('019acb00-0000-7000-8000-0000000a1e12', 'core-sw-01', 'コアスイッチの CPU 使用率が高い',
         'core-sw-01 の CPU 使用率が 15 分間 90% を超えています。', 'MEDIUM', 'ACKNOWLEDGED', 1, interval '3 hours'))
    AS a (id, alias, message, description, priority, status, occurrences, age) ON true
WHERE p.key = 'NET'
ON CONFLICT DO NOTHING;

INSERT INTO escalation_steps (support_desk_id, position, after_minutes, target)
SELECT p.id, s.position, s.after_minutes, s.target
FROM support_desks p
JOIN (VALUES (0, 15, 'NEXT_ON_CALL'), (1, 30, 'ADMINS')) AS s (position, after_minutes, target) ON true
WHERE p.key = 'NET'
ON CONFLICT DO NOTHING;
