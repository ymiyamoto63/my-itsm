SELECT set_config('app.tenant_id', '00000000-0000-0000-0000-000000000001', true);
SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO service_projects (key, name, description) VALUES
    ('IT', 'IT ヘルプデスク', 'PC、アカウント、ソフトウェアに関する依頼を受け付けます。'),
    ('GA', '総務', '備品や施設に関する依頼を受け付けます。')
ON CONFLICT (tenant_id, key) DO NOTHING;

UPDATE service_projects
SET portal_greeting = E'平日 9 時から 18 時まで受け付けています。\nメールやチャットがつながらないときは、内線 1234 にお電話ください。'
WHERE key = 'IT' AND portal_greeting = '';

INSERT INTO project_calendars (project_id, time_zone)
SELECT id, 'Asia/Tokyo' FROM service_projects WHERE key IN ('IT', 'GA')
ON CONFLICT (project_id) DO NOTHING;

INSERT INTO project_working_hours (project_id, day_of_week, start_time, end_time)
SELECT c.project_id, d.day_of_week, '09:00', '18:00'
FROM project_calendars c
JOIN service_projects p ON p.id = c.project_id AND p.key IN ('IT', 'GA')
CROSS JOIN (VALUES ('MONDAY'), ('TUESDAY'), ('WEDNESDAY'), ('THURSDAY'), ('FRIDAY')) AS d (day_of_week)
WHERE NOT EXISTS (SELECT 1 FROM project_working_hours existing WHERE existing.project_id = c.project_id);

INSERT INTO project_sla_goals (project_id, metric, priority, target_minutes)
SELECT p.id, g.metric, g.priority, g.target_minutes
FROM service_projects p
CROSS JOIN (VALUES
    ('FIRST_RESPONSE', 'HIGHEST', 30), ('FIRST_RESPONSE', 'HIGH', 60), ('FIRST_RESPONSE', 'MEDIUM', 240),
    ('FIRST_RESPONSE', 'LOW', 480), ('FIRST_RESPONSE', 'LOWEST', 960),
    ('RESOLUTION', 'HIGHEST', 240), ('RESOLUTION', 'HIGH', 480), ('RESOLUTION', 'MEDIUM', 960),
    ('RESOLUTION', 'LOW', 2400), ('RESOLUTION', 'LOWEST', 4800)
) AS g (metric, priority, target_minutes)
WHERE p.key IN ('IT', 'GA')
  AND NOT EXISTS (SELECT 1 FROM project_sla_goals existing WHERE existing.project_id = p.id);

INSERT INTO workflow_statuses (project_id, name, category, position, initial)
SELECT p.id, s.name, s.category, s.position, s.category = 'WAITING_FOR_SUPPORT'
FROM service_projects p
CROSS JOIN (VALUES
    ('サポート待ち', 'WAITING_FOR_SUPPORT', 0),
    ('対応中', 'IN_PROGRESS', 1),
    ('お客様の返信待ち', 'WAITING_FOR_CUSTOMER', 2),
    ('解決済み', 'RESOLVED', 3),
    ('完了', 'CLOSED', 4)
) AS s (name, category, position)
WHERE p.key IN ('IT', 'GA')
  AND NOT EXISTS (SELECT 1 FROM workflow_statuses existing WHERE existing.project_id = p.id);

INSERT INTO workflow_transitions (project_id, from_status_id, to_status_id)
SELECT f.project_id, f.id, t.id
FROM workflow_statuses f
JOIN service_projects p ON p.id = f.project_id AND p.key IN ('IT', 'GA')
JOIN workflow_statuses t ON t.project_id = f.project_id
JOIN (VALUES
    ('WAITING_FOR_SUPPORT', 'IN_PROGRESS'),
    ('WAITING_FOR_SUPPORT', 'WAITING_FOR_CUSTOMER'),
    ('WAITING_FOR_SUPPORT', 'RESOLVED'),
    ('IN_PROGRESS', 'WAITING_FOR_SUPPORT'),
    ('IN_PROGRESS', 'WAITING_FOR_CUSTOMER'),
    ('IN_PROGRESS', 'RESOLVED'),
    ('WAITING_FOR_CUSTOMER', 'IN_PROGRESS'),
    ('WAITING_FOR_CUSTOMER', 'RESOLVED'),
    ('RESOLVED', 'CLOSED'),
    ('RESOLVED', 'WAITING_FOR_SUPPORT')
) AS edge (from_category, to_category)
    ON edge.from_category = f.category AND edge.to_category = t.category
WHERE NOT EXISTS (SELECT 1 FROM workflow_transitions existing WHERE existing.project_id = f.project_id);

INSERT INTO request_types (project_id, name, description, work_category, standard_change, position)
SELECT p.id, t.name, t.description, t.work_category, t.standard_change, t.position
FROM (VALUES
    ('IT', 'PC・ソフトウェアのトラブル', '動かない、遅い、エラーが出るといった問題を報告します。', 'INCIDENT', false, 0),
    ('IT', 'アカウントの申請', '新しいアカウントや権限の追加を申請します。', 'SERVICE_REQUEST', false, 1),
    ('IT', '問題の調査', '繰り返し起きる障害の根本原因を調べます。', 'PROBLEM', false, 2),
    ('IT', 'システムの変更', 'サーバーや設定の変更を計画し、決めた時間帯に実施します。', 'CHANGE', false, 3),
    ('IT', '証明書の更新', '期限の近いサーバー証明書を、決まった手順で更新します。', 'CHANGE', true, 4),
    ('GA', '備品の購入', '業務で使う備品の購入を依頼します。', 'SERVICE_REQUEST', false, 0)
) AS t (project_key, name, description, work_category, standard_change, position)
JOIN service_projects p ON p.key = t.project_key
ON CONFLICT (project_id, name) DO UPDATE
SET work_category = EXCLUDED.work_category, standard_change = EXCLUDED.standard_change;

INSERT INTO request_type_fields
    (request_type_id, label, kind, required, options, position, shown_when_position, shown_when_option)
SELECT rt.id, f.label, f.kind, f.required, f.options, f.position, f.shown_when_position, f.shown_when_option
FROM (VALUES
    ('IT', 'PC・ソフトウェアのトラブル', '発生しているアプリ', 'SHORT_TEXT', false, '{}'::text[], 0, NULL::integer, NULL),
    ('IT', 'PC・ソフトウェアのトラブル', '影響の大きさ', 'SELECT', true, '{自分だけ,チーム全体,全社}'::text[], 1, NULL, NULL),
    ('IT', 'PC・ソフトウェアのトラブル', '止まっている業務', 'LONG_TEXT', true, '{}'::text[], 2, 1, '全社'),
    ('IT', 'アカウントの申請', '対象のシステム', 'SELECT', true, '{メール,社内 Wiki,経費精算}'::text[], 0, NULL, NULL),
    ('IT', 'アカウントの申請', '申請の理由', 'LONG_TEXT', true, '{}'::text[], 1, NULL, NULL),
    ('GA', '備品の購入', '品名', 'SHORT_TEXT', true, '{}'::text[], 0, NULL, NULL),
    ('GA', '備品の購入', '数量', 'NUMBER', true, '{}'::text[], 1, NULL, NULL),
    ('GA', '備品の購入', '希望の納期', 'DATE', false, '{}'::text[], 2, NULL, NULL),
    ('GA', '備品の購入', '上長の了承を得た', 'CHECKBOX', false, '{}'::text[], 3, NULL, NULL),
    ('GA', '備品の購入', '使う場面', 'MULTI_SELECT', false, '{会議,出張,在宅勤務}'::text[], 4, NULL, NULL)
) AS f (project_key, type_name, label, kind, required, options, position, shown_when_position, shown_when_option)
JOIN service_projects p ON p.key = f.project_key
JOIN request_types rt ON rt.project_id = p.id AND rt.name = f.type_name
WHERE NOT EXISTS (SELECT 1 FROM request_type_fields existing WHERE existing.request_type_id = rt.id);

INSERT INTO project_email_channels (project_id, address, request_type_id)
SELECT p.id, 'it@support.my-itsm.example', rt.id
FROM service_projects p
JOIN request_types rt ON rt.project_id = p.id AND rt.name = 'PC・ソフトウェアのトラブル'
WHERE p.key = 'IT'
ON CONFLICT (project_id) DO NOTHING;

INSERT INTO articles (project_id, title, body, published)
SELECT p.id, a.title, a.body, a.published
FROM (VALUES
    ('IT', 'VPN につながらないとき', E'まず PC を再起動してください。\n\nそれでもつながらない場合は、VPN アプリを最新の版に更新してから、もう一度サインインしてください。', true),
    ('IT', 'パスワードを忘れたとき', E'サインイン画面の「パスワードを忘れた」から再設定できます。\n\n再設定のメールが届かない場合は、迷惑メールのフォルダを確認してください。', true),
    ('IT', 'プリンターの設定 (作成中)', 'フロアごとの設定手順をまとめる。', false)
) AS a (project_key, title, body, published)
JOIN service_projects p ON p.key = a.project_key
WHERE NOT EXISTS (SELECT 1 FROM articles existing WHERE existing.project_id = p.id);
