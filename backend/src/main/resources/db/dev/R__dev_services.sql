SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO services (key, name, description, department_id)
SELECT d.key, d.name, d.description, m.id
FROM (VALUES
    ('NET', 'ネットワーク', '回線、VPN、ネットワークの監視に関する問い合わせを受け付けます。', 'ネットワーク部'),
    ('CLD', 'クラウド基盤', '仮想サーバー、ストレージ、バックアップに関する問い合わせを受け付けます。', 'クラウド部'),
    ('SEC', 'セキュリティ', 'ウイルス対策と脆弱性診断に関する問い合わせを受け付けます。', 'セキュリティ部'),
    ('SYS', 'このシステムへの問い合わせ', 'このサービスデスクの使い方や不具合に関する問い合わせを受け付けます。', 'システム管理部')
) AS d (key, name, description, department)
JOIN departments m ON m.name = d.department
ON CONFLICT (key) DO NOTHING;

UPDATE services
SET portal_greeting = E'平日 9 時から 18 時まで受け付けています。\n回線が止まっていて送れないときは、0120-000-000 にお電話ください。'
WHERE key = 'NET' AND portal_greeting = '';

UPDATE services SET replies_need_approval = true WHERE key = 'CLD';

UPDATE services s
SET portal_color = d.color, portal_icon = d.icon
FROM (VALUES
    ('NET', 'BLUE', 'NETWORK'),
    ('CLD', 'TEAL', 'CLOUD'),
    ('SEC', 'ROSE', 'SHIELD'),
    ('SYS', 'VIOLET', 'MONITOR')
) AS d (key, color, icon)
WHERE s.key = d.key AND s.portal_icon = 'HEADSET';

INSERT INTO workflow_statuses (service_id, name, category, position, initial)
SELECT p.id, s.name, s.category, s.position, s.category = 'WAITING_FOR_SUPPORT'
FROM services p
CROSS JOIN (VALUES
    ('サポート待ち', 'WAITING_FOR_SUPPORT', 0),
    ('対応中', 'IN_PROGRESS', 1),
    ('お客様の返信待ち', 'WAITING_FOR_CUSTOMER', 2),
    ('解決済み', 'RESOLVED', 3),
    ('完了', 'CLOSED', 4),
    ('委託先の対応待ち', 'WAITING_FOR_VENDOR', 5)
) AS s (name, category, position)
WHERE p.key IN ('NET', 'CLD', 'SEC', 'SYS')
  AND (s.category <> 'WAITING_FOR_VENDOR' OR p.key = 'NET')
  AND NOT EXISTS (SELECT 1 FROM workflow_statuses existing WHERE existing.service_id = p.id);

INSERT INTO workflow_transitions (service_id, from_status_id, to_status_id)
SELECT f.service_id, f.id, t.id
FROM workflow_statuses f
JOIN services p ON p.id = f.service_id AND p.key IN ('NET', 'CLD', 'SEC', 'SYS')
JOIN workflow_statuses t ON t.service_id = f.service_id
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
    ('RESOLVED', 'WAITING_FOR_SUPPORT'),
    ('IN_PROGRESS', 'WAITING_FOR_VENDOR'),
    ('WAITING_FOR_VENDOR', 'IN_PROGRESS'),
    ('WAITING_FOR_VENDOR', 'RESOLVED')
) AS edge (from_category, to_category)
    ON edge.from_category = f.category AND edge.to_category = t.category
WHERE NOT EXISTS (SELECT 1 FROM workflow_transitions existing WHERE existing.service_id = f.service_id);

INSERT INTO request_types (service_id, name, description, work_category, standard_change, position)
SELECT p.id, t.name, t.description, t.work_category, t.standard_change, t.position
FROM (VALUES
    ('NET', '通信の障害', 'つながらない、遅い、途中で切れるといった問題を報告します。', 'INCIDENT', false, 0),
    ('NET', '監視アカウントの申請', '監視の画面のアカウントや権限の追加を申請します。', 'SERVICE_REQUEST', false, 1),
    ('NET', '問題の調査', '繰り返し起きる障害の根本原因を調べます。', 'PROBLEM', false, 2),
    ('NET', '構成の変更', 'ルーターやファイアウォールの設定の変更を計画し、決めた時間帯に実施します。', 'CHANGE', false, 3),
    ('NET', '証明書の更新', '期限の近いサーバー証明書を、決まった手順で更新します。', 'CHANGE', true, 4),
    ('CLD', 'バックアップからの復元', '消したファイルやサーバーを、バックアップから元に戻すよう依頼します。', 'SERVICE_REQUEST', false, 1),
    ('CLD', 'サーバーの障害', '仮想サーバーが止まる、遅い、ディスクがいっぱいといった問題を報告します。', 'INCIDENT', false, 0),
    ('SEC', '脆弱性診断の申し込み', 'Web アプリやネットワークの脆弱性診断を申し込みます。', 'SERVICE_REQUEST', false, 0),
    ('SYS', '使い方の質問', 'このサービスデスクの画面や操作について質問します。', 'SERVICE_REQUEST', false, 0)
) AS t (service_key, name, description, work_category, standard_change, position)
JOIN services p ON p.key = t.service_key
ON CONFLICT (service_id, name) DO UPDATE
SET work_category = EXCLUDED.work_category, standard_change = EXCLUDED.standard_change;

INSERT INTO request_type_fields
    (request_type_id, label, kind, required, options, position, shown_when_position, shown_when_option)
SELECT rt.id, f.label, f.kind, f.required, f.options, f.position, f.shown_when_position, f.shown_when_option
FROM (VALUES
    ('NET', '通信の障害', '発生している拠点', 'SHORT_TEXT', false, '{}'::text[], 0, NULL::integer, NULL),
    ('NET', '通信の障害', '影響の大きさ', 'SELECT', true, '{自分だけ,チーム全体,全社}'::text[], 1, NULL, NULL),
    ('NET', '通信の障害', '止まっている業務', 'LONG_TEXT', true, '{}'::text[], 2, 1, '全社'),
    ('NET', '監視アカウントの申請', '対象のシステム', 'SELECT', true, '{監視ダッシュボード,ログ検索,構成管理}'::text[], 0, NULL, NULL),
    ('NET', '監視アカウントの申請', '申請の理由', 'LONG_TEXT', true, '{}'::text[], 1, NULL, NULL),
    ('CLD', 'サーバーの障害', '仮想サーバーの名前', 'SHORT_TEXT', true, '{}'::text[], 0, NULL, NULL),
    ('SEC', '脆弱性診断の申し込み', '診断の対象', 'SHORT_TEXT', true, '{}'::text[], 0, NULL, NULL),
    ('SEC', '脆弱性診断の申し込み', '対象のホスト数', 'NUMBER', true, '{}'::text[], 1, NULL, NULL),
    ('SEC', '脆弱性診断の申し込み', '希望の実施日', 'DATE', false, '{}'::text[], 2, NULL, NULL),
    ('SEC', '脆弱性診断の申し込み', '責任者の了承を得た', 'CHECKBOX', false, '{}'::text[], 3, NULL, NULL),
    ('SEC', '脆弱性診断の申し込み', '診断の種類', 'MULTI_SELECT', false, '{Web アプリ,ネットワーク,クラウドの設定}'::text[], 4, NULL, NULL)
) AS f (service_key, type_name, label, kind, required, options, position, shown_when_position, shown_when_option)
JOIN services p ON p.key = f.service_key
JOIN request_types rt ON rt.service_id = p.id AND rt.name = f.type_name
WHERE NOT EXISTS (SELECT 1 FROM request_type_fields existing WHERE existing.request_type_id = rt.id);

INSERT INTO service_email_channels (service_id, address, request_type_id)
SELECT p.id, 'net@support.my-itsm.example', rt.id
FROM services p
JOIN request_types rt ON rt.service_id = p.id AND rt.name = '通信の障害'
WHERE p.key = 'NET'
ON CONFLICT (service_id) DO NOTHING;

INSERT INTO articles (service_id, title, body, published, audience)
SELECT p.id, a.title, a.body, a.published, a.audience
FROM (VALUES
    ('NET', 'VPN につながらないとき', E'まず PC を再起動してください。\n\nそれでもつながらない場合は、VPN アプリを最新の版に更新してから、もう一度ログインしてください。', true, 'CONTRACTED'),
    ('NET', 'パスワードを忘れたとき', E'ログイン画面の「パスワードを忘れた」から再設定できます。\n\n再設定のメールが届かない場合は、迷惑メールのフォルダを確認してください。', true, 'PUBLIC'),
    ('NET', 'サンプル商事の拠点から VPN につなぐとき', E'サンプル商事の拠点では、専用の接続先 vpn-sample.my-itsm.example を使ってください。', true, 'CUSTOMERS'),
    ('NET', '回線が切れたときの一次切り分け', E'監視の画面で拠点のルーターの状態を確かめてから、回線の事業者に問い合わせてください。', true, 'STAFF'),
    ('NET', '拠点のルーターの設定 (作成中)', '拠点ごとの設定手順をまとめる。', false, 'CONTRACTED'),
    ('CLD', 'ディスクがいっぱいになったとき', E'不要なログを消すか、管理画面からディスクを広げてください。\n\n広げられないときは、このサービスに依頼してください。', true, 'CONTRACTED')
) AS a (service_key, title, body, published, audience)
JOIN services p ON p.key = a.service_key
WHERE NOT EXISTS (SELECT 1 FROM articles existing WHERE existing.service_id = p.id);
