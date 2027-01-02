SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO recurring_works (id, service_id, request_type_id, summary, details, reporter_id, priority, frequency,
    month_day, interval_months, time_of_day, starts_on, holiday_policy, next_run_at)
SELECT '6f1d6c1e-5a3b-4c2d-9e8f-000000000061', p.id, t.id, '{年月} のルーターの定期点検',
    'ログとファームウェアの版を確かめ、結果を社内メモに残す。', u.id, 'MEDIUM', 'MONTHLY', 1, 1, TIME '09:00',
    date_trunc('month', current_date)::date, 'AFTER',
    (date_trunc('month', current_date) + INTERVAL '1 month' + TIME '09:00') AT TIME ZONE 'Asia/Tokyo'
FROM services p
JOIN request_types t ON t.service_id = p.id AND t.name = '構成の変更'
JOIN users u ON u.email = 'network.lead@example.com'
WHERE p.key = 'NET'
ON CONFLICT (id) DO UPDATE SET reporter_id = EXCLUDED.reporter_id;
