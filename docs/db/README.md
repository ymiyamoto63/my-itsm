# DB の設計書

my-itsm が保存するデータの設計書。表をドメインに分け、ドメインごとに 1 つのファイル (`<ドメイン>.md`) に、論理設計と物理設計を続けて置く。ドメインはバックエンドの機能のグループ (`docs/architecture.md`) と同じで、表は、その表に行を足す機能のグループに属する。

- 論理設計 (ファイルの前半): 実体 (エンティティ)・属性・関連を、主題領域 (`## `) ごとに示す。ER 図では、ほかのドメインの表に `[ドメイン]` を付けて区別する。
- 物理設計 (ファイルの後半、`## 物理設計` の節): 表、列、型、制約、索引。

ドメインのファイルと、この文書の「ドメインの一覧」から後ろは、すべて `node scripts/check-db-docs.mjs --write` が生成する。手で編集しない。実体と属性の論理名と説明は、マイグレーション `backend/src/main/resources/db/migration/R__comments.sql` の `COMMENT ON TABLE` と `COMMENT ON COLUMN` に `<論理名>: <説明>` の形で書く。ドメインの名前と説明、主題領域の名前と説明とその表は `scripts/db-domains.json` に書く。表や列を足したら両方に足して生成し直す。足し忘れは `node scripts/check-db-docs.mjs` (CI でも実行) が見つける。

## 共通の方針

- **提供する会社は 1 つ**: 1 つのサービスデスクを、提供する会社 (自社) 1 社が多数の顧客企業に提供する。エージェントと管理者は自社のスタッフで、顧客企業 (とその部署) は組織で表す。お客様に見せる範囲 (自分の依頼、参加している依頼、組織に共有された依頼) はアプリが確かめる。アプリは表を持たない専用の DB ユーザーで接続する。
- **識別子**: 実体の ID は UUID (v7) で、DB が `uuidv7()` で採番する。時刻順に並ぶので、作成順の並べ替えにも使える。依頼の番号 (`SD-12` の `12`) は利用者に見せる別の識別子で、サービスごとの連番。
- **時刻**: 時刻はタイムゾーン付き (`timestamptz`) で持つ。営業時間や休日など、主管部の営業カレンダーのタイムゾーンで解釈する値だけはタイムゾーンなしの時刻・日付で持つ。
- **決まった値**: 状態や種類などの決まった値は、英大文字の文字列で持ち、名前が `_is_known` で終わる検査制約で値を限る。値の一覧はバックエンドの enum と一致する (`DatabaseSchemaTest` が検査する)。
- **関連の削除**: 親の実体を消すと消えるべき子 (サービスの設定、依頼のコメントなど) は親と一緒に消える (`ON DELETE CASCADE`)。参照が消えても残すべき記録 (依頼のリクエストタイプ、アラートの依頼など) は参照を空にする (`ON DELETE SET NULL`)。利用者は無効化して残すので、利用者を参照する記録は原則として利用者と一緒には消えない。
- **同じサービスの中の参照**: 依頼のステータスやリクエストタイプ、ワークフローの遷移などは、(ID, サービス) の組を参照して、別のサービスのものを指せないようにする。
- **一意性**: 名前の重複を許さないもの (組織名、サービス名など) は、大文字と小文字を区別せずに一意にする。
- **型・制約・秘密の値**: 秘密の値 (パスワード、API トークン、Webhook や連携のトークン) はハッシュだけを持つ。避ける型、null を許す boolean、主キーか一意の索引の無い表、重複した索引、`_hash` で終わらない秘密の列は `DatabaseSchemaTest` が検査し、失敗の文が直し方を示す (この文書に一覧は置かない)。

## ドメインの一覧

ここから後ろは `node scripts/check-db-docs.mjs --write` が生成する。手で編集しない。

| ドメイン | 内容 | 表の数 | 設計書 |
| --- | --- | ---: | --- |
| 基盤 (`platform`) | ほかのすべてのドメインが使う、利用者、顧客企業と組織、主管部、サービス、リクエストタイプ、ワークフロー、チーム、営業時間と、サービスデスク全体の設定。バックエンドの `platform` グループの機能 (identity、organization、department、itservice、team、workflow、branding) が持つ。 | 26 | [platform.md](platform.md) |
| 構成 (`configuration`) | 提供しているサービスと顧客企業との契約、依頼に結び付ける資産 (PC やライセンスなど)。バックエンドの `configuration` グループの機能 (servicecatalog、contract、asset) が持つ。 | 10 | [configuration.md](configuration.md) |
| セルフサービス (`selfservice`) | お客様が自分で解決するための記事と、ポータルに出すお知らせ。バックエンドの `selfservice` グループの機能 (knowledge、helpcenter、announcement) が持つ。 | 6 | [selfservice.md](selfservice.md) |
| サービスデスク (`servicedesk`) | お客様やエージェントが出した依頼と、その対応の記録。バックエンドの `servicedesk` グループの機能 (request、task、stafffield、sla など) が持つ。 | 35 | [servicedesk.md](servicedesk.md) |
| ITSM (`itsm`) | 重大インシデント・問題・変更として扱う依頼に付ける記録、依頼の影響するサービス、変更の凍結期間、顧客企業ごとのメンテナンスの時間帯。バックエンドの `itsm` グループの機能 (majorincident、problem、change、affectedservice、requestannouncement、maintenancewindow) が持つ。 | 7 | [itsm.md](itsm.md) |
| 当番とアラート (`alerting`) | 監視ツールからのアラートを受け、オンコールの当番に知らせ、応答がなければエスカレーションする。バックエンドの `alerting` グループの機能 (alert、oncall) が持つ。 | 7 | [alerting.md](alerting.md) |
| 自動化と連携 (`integration`) | メールや Webhook による依頼の受付、お客様への通知、自動化のルール、AI アシスタントへの同期の記録、毎朝のまとめの設定。バックエンドの `integration` グループの機能 (intake、notification、automation、assistant、digest) が持つ。 | 9 | [integration.md](integration.md) |
| 分析と監査 (`analytics`) | 作業時間の記録、管理者の設定変更の監査ログ、顧客企業への月次の報告の送り先。バックエンドの `analytics` グループの機能 (worklog、audit、monthlyreport) が持つ。 | 4 | [analytics.md](analytics.md) |

## ドメインの間の参照

矢印は外部キーの向き (参照する表のドメインから、参照される表のドメインへ) で、数は外部キーの数。

```mermaid
flowchart LR
    platform["基盤 (platform)"]
    configuration["構成 (configuration)"]
    selfservice["セルフサービス (selfservice)"]
    servicedesk["サービスデスク (servicedesk)"]
    itsm["ITSM (itsm)"]
    alerting["当番とアラート (alerting)"]
    integration["自動化と連携 (integration)"]
    analytics["分析と監査 (analytics)"]
    configuration -->|10| platform
    selfservice -->|7| platform
    servicedesk -->|43| platform
    servicedesk -->|5| configuration
    servicedesk -->|1| selfservice
    itsm -->|4| platform
    itsm -->|1| selfservice
    itsm -->|5| servicedesk
    alerting -->|10| platform
    alerting -->|1| servicedesk
    integration -->|4| platform
    integration -->|2| servicedesk
    analytics -->|4| platform
    analytics -->|1| servicedesk
```

## 物理設計の概要

| 項目 | 値 |
| --- | --- |
| DBMS | PostgreSQL (`postgres:18.7-alpine`) |
| スキーマ | `public` |
| 最新のマイグレーション | `V5__search_requests_by_trigram.sql` |
| 表の数 | 104 |
| 列の数 | 554 |
| 外部キーの数 | 178 |

## 表の一覧

| 表 | 論理名 | ドメイン | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- | --- |
| [`activity_mentions`](servicedesk.md#activity_mentions) | メンション | `servicedesk` | 依頼 | `V1__init.sql` |
| [`alert_escalations`](alerting.md#alert_escalations) | アラートのエスカレーション | `alerting` | アラート | `V1__init.sql` |
| [`alert_integrations`](alerting.md#alert_integrations) | アラートの連携 | `alerting` | アラート | `V1__init.sql` |
| [`alerts`](alerting.md#alerts) | アラート | `alerting` | アラート | `V1__init.sql` |
| [`announcement_customers`](selfservice.md#announcement_customers) | お知らせの顧客 | `selfservice` | お知らせ | `V1__init.sql` |
| [`announcements`](selfservice.md#announcements) | お知らせ | `selfservice` | お知らせ | `V1__init.sql` |
| [`api_tokens`](platform.md#api_tokens) | API トークン | `platform` | 利用者と組織 | `V1__init.sql` |
| [`approval_delegations`](servicedesk.md#approval_delegations) | 承認の代理 | `servicedesk` | 承認 | `V1__init.sql` |
| [`article_customers`](selfservice.md#article_customers) | 記事の顧客 | `selfservice` | ナレッジ | `V1__init.sql` |
| [`article_feedback`](selfservice.md#article_feedback) | 記事の評価 | `selfservice` | ナレッジ | `V1__init.sql` |
| [`article_thumbnails`](selfservice.md#article_thumbnails) | 記事のサムネイル | `selfservice` | ナレッジ | `V1__init.sql` |
| [`articles`](selfservice.md#articles) | 記事 | `selfservice` | ナレッジ | `V1__init.sql` |
| [`asset_relations`](configuration.md#asset_relations) | 資産の関係 | `configuration` | 資産 | `V1__init.sql` |
| [`asset_types`](configuration.md#asset_types) | 資産の種類 | `configuration` | 資産 | `V1__init.sql` |
| [`assets`](configuration.md#assets) | 資産 | `configuration` | 資産 | `V1__init.sql` |
| [`assistant_settings`](integration.md#assistant_settings) | AI アシスタントの設定 | `integration` | AI アシスタントの設定 | `V1__init.sql` |
| [`attachments`](servicedesk.md#attachments) | 添付ファイル | `servicedesk` | 依頼 | `V1__init.sql` |
| [`audit_entries`](analytics.md#audit_entries) | 監査ログ | `analytics` | 監査ログ | `V1__init.sql` |
| [`automation_rules`](integration.md#automation_rules) | 自動化のルール | `integration` | 自動化 | `V1__init.sql` |
| [`automation_runs`](integration.md#automation_runs) | 自動化の実行記録 | `integration` | 自動化 | `V1__init.sql` |
| [`branding`](platform.md#branding) | サービスデスクの設定 | `platform` | 利用者と組織 | `V1__init.sql` |
| [`change_freezes`](itsm.md#change_freezes) | 変更の凍結期間 | `itsm` | 変更の凍結期間 | `V1__init.sql` |
| [`change_records`](itsm.md#change_records) | 変更の記録 | `itsm` | 重大インシデント・問題・変更 | `V1__init.sql` |
| [`contract_options`](configuration.md#contract_options) | 契約で足したオプション | `configuration` | サービスと契約 | `V1__init.sql` |
| [`contracts`](configuration.md#contracts) | 契約 | `configuration` | サービスと契約 | `V1__init.sql` |
| [`customer_companies`](platform.md#customer_companies) | 顧客企業 | `platform` | 利用者と組織 | `V1__init.sql` |
| [`customer_notice_templates`](integration.md#customer_notice_templates) | お客様への通知のテンプレート | `integration` | お客様への通知 | `V1__init.sql` |
| [`department_calendars`](platform.md#department_calendars) | 営業カレンダー | `platform` | 営業時間 | `V1__init.sql` |
| [`department_holidays`](platform.md#department_holidays) | 休日 | `platform` | 営業時間 | `V1__init.sql` |
| [`department_members`](platform.md#department_members) | 主管部の所属者 | `platform` | 主管部 | `V1__init.sql` |
| [`department_working_hours`](platform.md#department_working_hours) | 営業時間 | `platform` | 営業時間 | `V1__init.sql` |
| [`departments`](platform.md#departments) | 主管部 | `platform` | 主管部 | `V1__init.sql` |
| [`escalation_steps`](alerting.md#escalation_steps) | エスカレーションの手順 | `alerting` | アラート | `V1__init.sql` |
| [`legal_holds`](servicedesk.md#legal_holds) | 削除の保留 | `servicedesk` | 保存期間と削除の保留 | `V1__init.sql` |
| [`limited_attempts`](platform.md#limited_attempts) | 回数を制限する試行 | `platform` | 利用者と組織 | `V1__init.sql` |
| [`logos`](platform.md#logos) | ロゴ | `platform` | 利用者と組織 | `V1__init.sql` |
| [`maintenance_windows`](itsm.md#maintenance_windows) | メンテナンスの時間帯 | `itsm` | メンテナンスの時間帯 | `V1__init.sql` |
| [`major_incidents`](itsm.md#major_incidents) | 重大インシデント | `itsm` | 重大インシデント・問題・変更 | `V1__init.sql` |
| [`monthly_report_recipients`](analytics.md#monthly_report_recipients) | 月次の報告の送り先 | `analytics` | 月次の報告 | `V1__init.sql` |
| [`monthly_reports`](analytics.md#monthly_reports) | 月次の報告 | `analytics` | 月次の報告 | `V1__init.sql` |
| [`oauth_clients`](platform.md#oauth_clients) | MCP のクライアント | `platform` | 利用者と組織 | `V1__init.sql` |
| [`oauth_codes`](platform.md#oauth_codes) | 認可コード | `platform` | 利用者と組織 | `V1__init.sql` |
| [`on_call_members`](alerting.md#on_call_members) | オンコールのメンバー | `alerting` | オンコール | `V1__init.sql` |
| [`on_call_overrides`](alerting.md#on_call_overrides) | オンコールの代わり | `alerting` | オンコール | `V1__init.sql` |
| [`on_call_rotations`](alerting.md#on_call_rotations) | オンコールのローテーション | `alerting` | オンコール | `V1__init.sql` |
| [`organization_members`](platform.md#organization_members) | 組織のメンバー | `platform` | 利用者と組織 | `V1__init.sql` |
| [`organizations`](platform.md#organizations) | 組織 | `platform` | 利用者と組織 | `V1__init.sql` |
| [`outgoing_mails`](integration.md#outgoing_mails) | 送信待ちのメール | `integration` | お客様への通知 | `V1__init.sql` |
| [`outgoing_webhooks`](integration.md#outgoing_webhooks) | 送信待ちの Webhook | `integration` | 自動化 | `V2__outgoing_webhooks.sql` |
| [`password_setup_tokens`](platform.md#password_setup_tokens) | パスワード設定トークン | `platform` | 利用者と組織 | `V1__init.sql` |
| [`plan_sla_calendars`](servicedesk.md#plan_sla_calendars) | プランの SLA を測る時間 | `servicedesk` | SLA | `V1__init.sql` |
| [`plan_sla_goals`](servicedesk.md#plan_sla_goals) | プランの SLA 目標 | `servicedesk` | SLA | `V1__init.sql` |
| [`problem_records`](itsm.md#problem_records) | 問題の記録 | `itsm` | 重大インシデント・問題・変更 | `V1__init.sql` |
| [`received_mails`](integration.md#received_mails) | 受信済みのメール | `integration` | 受付チャネル | `V1__init.sql` |
| [`recurring_works`](servicedesk.md#recurring_works) | 定期作業 | `servicedesk` | 定期作業 | `V1__init.sql` |
| [`reply_templates`](servicedesk.md#reply_templates) | 返信の定型文 | `servicedesk` | 対応の支援 | `V1__init.sql` |
| [`request_activity`](servicedesk.md#request_activity) | 依頼の履歴 | `servicedesk` | 依頼 | `V1__init.sql` |
| [`request_announcements`](itsm.md#request_announcements) | 依頼のお知らせ | `itsm` | 依頼のお知らせ | `V1__init.sql` |
| [`request_approval_approvers`](servicedesk.md#request_approval_approvers) | 依頼の承認者 | `servicedesk` | 承認 | `V1__init.sql` |
| [`request_approvals`](servicedesk.md#request_approvals) | 依頼の承認 | `servicedesk` | 承認 | `V1__init.sql` |
| [`request_articles`](servicedesk.md#request_articles) | 依頼から作った記事 | `servicedesk` | 依頼とほかの情報の結び付き | `V1__init.sql` |
| [`request_assets`](servicedesk.md#request_assets) | 依頼の資産 | `servicedesk` | 依頼とほかの情報の結び付き | `V1__init.sql` |
| [`request_comments`](servicedesk.md#request_comments) | 依頼のコメント | `servicedesk` | 依頼 | `V4__split_request_comments.sql` |
| [`request_key_aliases`](servicedesk.md#request_key_aliases) | 依頼の元の番号 | `servicedesk` | 依頼 | `V1__init.sql` |
| [`request_labels`](servicedesk.md#request_labels) | 依頼のラベル | `servicedesk` | 依頼 | `V1__init.sql` |
| [`request_links`](servicedesk.md#request_links) | 依頼の関連 | `servicedesk` | 依頼 | `V1__init.sql` |
| [`request_mail_copies`](servicedesk.md#request_mail_copies) | 依頼のメールだけの関係者 | `servicedesk` | 依頼 | `V1__init.sql` |
| [`request_participants`](servicedesk.md#request_participants) | 依頼の関係者 | `servicedesk` | 依頼 | `V1__init.sql` |
| [`request_services`](itsm.md#request_services) | 依頼の影響するサービス | `itsm` | 影響するサービス | `V1__init.sql` |
| [`request_sla_results`](servicedesk.md#request_sla_results) | 依頼の SLA の結果 | `servicedesk` | SLA | `V1__init.sql` |
| [`request_tasks`](servicedesk.md#request_tasks) | 依頼のタスク | `servicedesk` | スタッフ用の項目とタスク | `V1__init.sql` |
| [`request_type_fields`](platform.md#request_type_fields) | リクエストタイプのフィールド | `platform` | リクエストタイプとフィールド | `V1__init.sql` |
| [`request_type_options`](configuration.md#request_type_options) | リクエストタイプの必要なオプション | `configuration` | サービスと契約 | `V1__init.sql` |
| [`request_type_sla_goals`](servicedesk.md#request_type_sla_goals) | リクエストタイプの SLA 目標 | `servicedesk` | SLA | `V1__init.sql` |
| [`request_type_tasks`](servicedesk.md#request_type_tasks) | リクエストタイプのタスクのテンプレート | `servicedesk` | スタッフ用の項目とタスク | `V1__init.sql` |
| [`request_types`](platform.md#request_types) | リクエストタイプ | `platform` | リクエストタイプとフィールド | `V1__init.sql` |
| [`request_vendors`](servicedesk.md#request_vendors) | 依頼の委託先 | `servicedesk` | 委託先 | `V1__init.sql` |
| [`request_webhooks`](platform.md#request_webhooks) | 依頼の Webhook | `platform` | 受付チャネルの設定 | `V1__init.sql` |
| [`retention_policies`](servicedesk.md#retention_policies) | データの保存期間 | `servicedesk` | 保存期間と削除の保留 | `V1__init.sql` |
| [`satisfaction_ratings`](servicedesk.md#satisfaction_ratings) | 満足度の評価 | `servicedesk` | 対応の支援 | `V1__init.sql` |
| [`saved_queue_filters`](servicedesk.md#saved_queue_filters) | 保存フィルター | `servicedesk` | 対応の支援 | `V1__init.sql` |
| [`service_assets`](configuration.md#service_assets) | サービスを支える資産 | `configuration` | 資産 | `V1__init.sql` |
| [`service_email_channels`](platform.md#service_email_channels) | メールの受け口 | `platform` | 受付チャネルの設定 | `V1__init.sql` |
| [`service_file_customers`](servicedesk.md#service_file_customers) | 配布ファイルの顧客 | `servicedesk` | 配布ファイル | `V1__init.sql` |
| [`service_files`](servicedesk.md#service_files) | 配布ファイル | `servicedesk` | 配布ファイル | `V1__init.sql` |
| [`service_options`](configuration.md#service_options) | オプション | `configuration` | サービスと契約 | `V1__init.sql` |
| [`service_plan_options`](configuration.md#service_plan_options) | プランが含むオプション | `configuration` | サービスと契約 | `V1__init.sql` |
| [`service_plans`](configuration.md#service_plans) | プラン | `configuration` | サービスと契約 | `V1__init.sql` |
| [`service_requests`](servicedesk.md#service_requests) | 依頼 | `servicedesk` | 依頼 | `V1__init.sql` |
| [`services`](platform.md#services) | サービス | `platform` | サービス | `V1__init.sql` |
| [`sla_metric_goals`](servicedesk.md#sla_metric_goals) | SLA の指標の目標 | `servicedesk` | SLA | `V1__init.sql` |
| [`sla_metrics`](servicedesk.md#sla_metrics) | SLA の指標 | `servicedesk` | SLA | `V1__init.sql` |
| [`staff_digests`](integration.md#staff_digests) | スタッフの毎朝のまとめ | `integration` | 毎朝のまとめ | `V1__init.sql` |
| [`staff_field_values`](servicedesk.md#staff_field_values) | スタッフ用の項目の値 | `servicedesk` | スタッフ用の項目とタスク | `V1__init.sql` |
| [`staff_fields`](servicedesk.md#staff_fields) | スタッフ用の項目 | `servicedesk` | スタッフ用の項目とタスク | `V1__init.sql` |
| [`team_digests`](integration.md#team_digests) | チームの毎朝のまとめ | `integration` | 毎朝のまとめ | `V1__init.sql` |
| [`team_members`](platform.md#team_members) | チームのメンバー | `platform` | チーム | `V1__init.sql` |
| [`teams`](platform.md#teams) | チーム | `platform` | チーム | `V1__init.sql` |
| [`users`](platform.md#users) | 利用者 | `platform` | 利用者と組織 | `V1__init.sql` |
| [`vendors`](servicedesk.md#vendors) | 委託先 | `servicedesk` | 委託先 | `V1__init.sql` |
| [`work_logs`](analytics.md#work_logs) | 作業時間 | `analytics` | 作業時間 | `V1__init.sql` |
| [`workflow_status_approvers`](platform.md#workflow_status_approvers) | ステータスの承認者 | `platform` | ワークフロー | `V1__init.sql` |
| [`workflow_statuses`](platform.md#workflow_statuses) | ステータス | `platform` | ワークフロー | `V1__init.sql` |
| [`workflow_transitions`](platform.md#workflow_transitions) | ステータスの遷移 | `platform` | ワークフロー | `V1__init.sql` |
