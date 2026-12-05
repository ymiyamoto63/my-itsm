# DB の設計書

my-itsm が保存するデータの設計書。表をドメインに分け、ドメインごとに論理設計書と物理設計書を置く。ドメインはバックエンドの機能のグループ (`docs/architecture.md`) と同じで、表は、その表に行を足す機能のグループに属する。

- 論理設計書 (`logical/<ドメイン>.md`): 実体 (エンティティ)・属性・関連を、主題領域 (`## `) ごとに説明する。実体と属性の説明は手で書き、主題領域ごとの ER 図は生成する。ER 図では、ほかのドメインの表に `[ドメイン]` を付けて区別する。
- 物理設計書 (`physical/<ドメイン>.md`): 表、列、型、制約、索引。すべて生成する。

論理設計書の実体と属性は、マイグレーションを適用した DB の表と列に 1 対 1 で対応する。`node scripts/check-db-docs.mjs` (CI でも実行) は、表や列に対応する実体や属性がないとき、ないものを書いたとき、表がどのドメインにもないとき、表に行を足す機能のグループと違うドメインに書いたときに失敗する。表や列を足したら、そのドメインの論理設計書に実体と属性を書き、`node scripts/check-db-docs.mjs --write` で ER 図、物理設計書、この文書の「ドメインの一覧」から後ろを作り直す。生成する部分は手で編集しない。

## 共通の方針

- **提供する会社は 1 つ**: 1 つのサービスデスクを、提供する会社 (自社) 1 社が多数の顧客企業に提供する。エージェントと管理者は自社のスタッフで、顧客企業 (とその部署) は組織で表す。お客様に見せる範囲 (自分の依頼、参加している依頼、組織に共有された依頼) はアプリが確かめる。アプリは表を持たない専用の DB ユーザーで接続する。
- **識別子**: 実体の ID は UUID (v7) で、DB が `uuidv7()` で採番する。時刻順に並ぶので、作成順の並べ替えにも使える。依頼の番号 (`SD-12` の `12`) は利用者に見せる別の識別子で、プロジェクトごとの連番。
- **時刻**: 時刻はタイムゾーン付き (`timestamptz`) で持つ。営業時間や祝日など、プロジェクトのタイムゾーンで解釈する値だけはタイムゾーンなしの時刻・日付で持つ。
- **決まった値**: 状態や種類などの決まった値は、英大文字の文字列で持ち、名前が `_is_known` で終わる検査制約で値を限る。値の一覧はバックエンドの enum と一致する (`DatabaseSchemaTest` が検査する)。
- **関連の削除**: 親の実体を消すと消えるべき子 (プロジェクトの設定、依頼のコメントなど) は親と一緒に消える (`ON DELETE CASCADE`)。参照が消えても残すべき記録 (依頼の依頼タイプ、アラートの依頼など) は参照を空にする (`ON DELETE SET NULL`)。利用者は無効化して残すので、利用者を参照する記録は原則として利用者と一緒には消えない。
- **同じプロジェクトの中の参照**: 依頼のステータスや依頼タイプ、ワークフローの遷移などは、(ID, プロジェクト) の組を参照して、別のプロジェクトのものを指せないようにする。
- **一意性**: 名前の重複を許さないもの (組織名、サービス名など) は、大文字と小文字を区別せずに一意にする。
- **秘密の値**: パスワード、API トークン、Webhook や連携のトークンはハッシュだけを持つ。

## ドメインの一覧

ここから後ろは `node scripts/check-db-docs.mjs --write` が生成する。手で編集しない。

| ドメイン | 内容 | 表の数 | 論理設計書 | 物理設計書 |
| --- | --- | ---: | --- | --- |
| 基盤 (`platform`) | ほかのすべてのドメインが使う、利用者、顧客企業と組織、サービスプロジェクト、依頼タイプ、ワークフロー、チーム、営業時間と、サービスデスク全体の設定。バックエンドの `platform` グループの機能 (identity、organization、project、team、workflow、branding) が持つ。 | 24 | [logical/platform.md](logical/platform.md) | [physical/platform.md](physical/platform.md) |
| 構成 (`configuration`) | 提供しているサービスと顧客企業との契約、依頼に結び付ける資産 (PC やライセンスなど)。バックエンドの `configuration` グループの機能 (servicecatalog、contract、asset) が持つ。 | 11 | [logical/configuration.md](logical/configuration.md) | [physical/configuration.md](physical/configuration.md) |
| セルフサービス (`selfservice`) | お客様が自分で解決するための記事と、ポータルに出すお知らせ。バックエンドの `selfservice` グループの機能 (knowledge、helpcenter、announcement) が持つ。 | 4 | [logical/selfservice.md](logical/selfservice.md) | [physical/selfservice.md](physical/selfservice.md) |
| サービスデスク (`servicedesk`) | お客様やエージェントが出した依頼と、その対応の記録。バックエンドの `servicedesk` グループの機能 (request、task、stafffield、triage、slametric など) が持つ。 | 24 | [logical/servicedesk.md](logical/servicedesk.md) | [physical/servicedesk.md](physical/servicedesk.md) |
| ITSM (`itsm`) | 重大インシデント・問題・変更として扱う依頼に付ける記録と、依頼の影響するサービス。バックエンドの `itsm` グループの機能 (majorincident、problem、change、affectedservice) が持つ。 | 4 | [logical/itsm.md](logical/itsm.md) | [physical/itsm.md](physical/itsm.md) |
| 当番とアラート (`alerting`) | 監視ツールからのアラートを受け、オンコールの当番に知らせ、応答がなければエスカレーションする。バックエンドの `alerting` グループの機能 (alert、oncall) が持つ。 | 7 | [logical/alerting.md](logical/alerting.md) | [physical/alerting.md](physical/alerting.md) |
| 自動化と連携 (`integration`) | メールや Webhook による依頼の受付、お客様への通知、自動化のルール。バックエンドの `integration` グループの機能 (intake、notification、automation) が持つ。 | 5 | [logical/integration.md](logical/integration.md) | [physical/integration.md](physical/integration.md) |
| 分析と監査 (`analytics`) | 作業時間の記録と、管理者の設定変更の監査ログ。バックエンドの `analytics` グループの機能 (worklog、audit) が持つ。 | 2 | [logical/analytics.md](logical/analytics.md) | [physical/analytics.md](physical/analytics.md) |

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
    configuration -->|6| platform
    selfservice -->|3| platform
    servicedesk -->|29| platform
    servicedesk -->|2| configuration
    servicedesk -->|1| selfservice
    itsm -->|2| platform
    itsm -->|1| configuration
    itsm -->|5| servicedesk
    alerting -->|10| platform
    alerting -->|1| servicedesk
    integration -->|3| platform
    integration -->|2| servicedesk
    analytics -->|2| platform
    analytics -->|1| servicedesk
```

## 物理設計の概要

| 項目 | 値 |
| --- | --- |
| DBMS | PostgreSQL (`postgres:18.7-alpine`) |
| スキーマ | `public` |
| 最新のマイグレーション | `V95__require_options_for_request_types.sql` |
| 表の数 | 81 |
| 列の数 | 415 |
| 外部キーの数 | 140 |

## 表の一覧

| 表 | 論理名 | ドメイン | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- | --- |
| [`activity_mentions`](physical/servicedesk.md#activity_mentions) | メンション | `servicedesk` | 依頼 | `V44__create_activity_mentions.sql` |
| [`alert_escalations`](physical/alerting.md#alert_escalations) | アラートのエスカレーション | `alerting` | アラート | `V39__create_escalation_steps.sql` |
| [`alert_integrations`](physical/alerting.md#alert_integrations) | アラートの連携 | `alerting` | アラート | `V38__create_alerts.sql` |
| [`alerts`](physical/alerting.md#alerts) | アラート | `alerting` | アラート | `V38__create_alerts.sql` |
| [`announcements`](physical/selfservice.md#announcements) | お知らせ | `selfservice` | お知らせ | `V52__create_announcements.sql` |
| [`api_tokens`](physical/platform.md#api_tokens) | API トークン | `platform` | 利用者と組織 | `V33__create_api_tokens.sql` |
| [`article_feedback`](physical/selfservice.md#article_feedback) | 記事の評価 | `selfservice` | ナレッジベース | `V15__create_article_feedback.sql` |
| [`article_thumbnails`](physical/selfservice.md#article_thumbnails) | 記事のサムネイル | `selfservice` | ナレッジベース | `V21__create_article_thumbnails.sql` |
| [`articles`](physical/selfservice.md#articles) | 記事 | `selfservice` | ナレッジベース | `V14__create_articles.sql` |
| [`asset_relations`](physical/configuration.md#asset_relations) | 資産の関係 | `configuration` | 資産 | `V81__create_asset_relations.sql` |
| [`asset_types`](physical/configuration.md#asset_types) | 資産の種類 | `configuration` | 資産 | `V20__create_assets.sql` |
| [`assets`](physical/configuration.md#assets) | 資産 | `configuration` | 資産 | `V20__create_assets.sql` |
| [`attachments`](physical/servicedesk.md#attachments) | 添付ファイル | `servicedesk` | 依頼 | `V35__create_attachments.sql` |
| [`audit_entries`](physical/analytics.md#audit_entries) | 監査ログ | `analytics` | 監査ログ | `V31__create_audit_entries.sql` |
| [`automation_rules`](physical/integration.md#automation_rules) | 自動化のルール | `integration` | 自動化 | `V16__create_automation_rules.sql` |
| [`automation_runs`](physical/integration.md#automation_runs) | 自動化の実行記録 | `integration` | 自動化 | `V16__create_automation_rules.sql` |
| [`branding`](physical/platform.md#branding) | サービスデスクの設定 | `platform` | 利用者と組織 | `V86__serve_every_customer_from_one_service_desk.sql` |
| [`change_records`](physical/itsm.md#change_records) | 変更の記録 | `itsm` | 重大インシデント・問題・変更 | `V69__add_change_records.sql` |
| [`contract_options`](physical/configuration.md#contract_options) | 契約で足したオプション | `configuration` | サービスと契約 | `V94__choose_plans_in_contracts.sql` |
| [`contracts`](physical/configuration.md#contracts) | 契約 | `configuration` | サービスと契約 | `V89__add_contracts.sql` |
| [`customer_companies`](physical/platform.md#customer_companies) | 顧客企業 | `platform` | 利用者と組織 | `V88__add_customer_companies.sql` |
| [`customer_notice_templates`](physical/integration.md#customer_notice_templates) | お客様への通知のひな形 | `integration` | お客様への通知 | `V26__create_customer_notice_templates.sql` |
| [`escalation_steps`](physical/alerting.md#escalation_steps) | エスカレーションの手順 | `alerting` | アラート | `V39__create_escalation_steps.sql` |
| [`logos`](physical/platform.md#logos) | ロゴ | `platform` | 利用者と組織 | `V86__serve_every_customer_from_one_service_desk.sql` |
| [`major_incidents`](physical/itsm.md#major_incidents) | 重大インシデント | `itsm` | 重大インシデント・問題・変更 | `V55__create_major_incidents.sql` |
| [`on_call_members`](physical/alerting.md#on_call_members) | オンコールのメンバー | `alerting` | オンコール | `V37__create_on_call_rotations.sql` |
| [`on_call_overrides`](physical/alerting.md#on_call_overrides) | オンコールの代わり | `alerting` | オンコール | `V37__create_on_call_rotations.sql` |
| [`on_call_rotations`](physical/alerting.md#on_call_rotations) | オンコールのローテーション | `alerting` | オンコール | `V37__create_on_call_rotations.sql` |
| [`organization_members`](physical/platform.md#organization_members) | 組織のメンバー | `platform` | 利用者と組織 | `V11__create_organizations.sql` |
| [`organizations`](physical/platform.md#organizations) | 組織 | `platform` | 利用者と組織 | `V11__create_organizations.sql` |
| [`password_setup_tokens`](physical/platform.md#password_setup_tokens) | パスワード設定トークン | `platform` | 利用者と組織 | `V29__add_account_management.sql` |
| [`problem_records`](physical/itsm.md#problem_records) | 問題の記録 | `itsm` | 重大インシデント・問題・変更 | `V66__create_problem_records.sql` |
| [`project_agents`](physical/platform.md#project_agents) | プロジェクトのエージェント | `platform` | サービスプロジェクト | `V63__add_project_agents.sql` |
| [`project_calendars`](physical/platform.md#project_calendars) | 営業カレンダー | `platform` | 営業時間 | `V7__create_business_calendars.sql` |
| [`project_email_channels`](physical/platform.md#project_email_channels) | メールの受付窓口 | `platform` | 受付チャネルの設定 | `V9__create_email_channels.sql` |
| [`project_holidays`](physical/platform.md#project_holidays) | 祝日 | `platform` | 営業時間 | `V7__create_business_calendars.sql` |
| [`project_sla_goals`](physical/servicedesk.md#project_sla_goals) | プロジェクトの SLA 目標 | `servicedesk` | SLA | `V8__create_sla_goals.sql` |
| [`project_working_hours`](physical/platform.md#project_working_hours) | 営業時間 | `platform` | 営業時間 | `V7__create_business_calendars.sql` |
| [`received_mails`](physical/integration.md#received_mails) | 受信済みのメール | `integration` | 受付チャネル | `V9__create_email_channels.sql` |
| [`reply_templates`](physical/servicedesk.md#reply_templates) | 返信の定型文 | `servicedesk` | 対応の支援 | `V43__create_reply_templates.sql` |
| [`request_activity`](physical/servicedesk.md#request_activity) | 依頼の履歴 | `servicedesk` | 依頼 | `V5__add_request_handling.sql` |
| [`request_approval_approvers`](physical/servicedesk.md#request_approval_approvers) | 依頼の承認者 | `servicedesk` | 承認 | `V13__create_approvals.sql` |
| [`request_approvals`](physical/servicedesk.md#request_approvals) | 依頼の承認 | `servicedesk` | 承認 | `V13__create_approvals.sql` |
| [`request_articles`](physical/servicedesk.md#request_articles) | 依頼から作った記事 | `servicedesk` | 依頼とほかの情報の結び付き | `V85__create_request_articles.sql` |
| [`request_assessments`](physical/servicedesk.md#request_assessments) | 依頼の影響度と緊急度 | `servicedesk` | エージェント用フィールドとタスク | `V83__create_request_assessments.sql` |
| [`request_assets`](physical/servicedesk.md#request_assets) | 依頼の資産 | `servicedesk` | 依頼とほかの情報の結び付き | `V20__create_assets.sql` |
| [`request_intake_services`](physical/servicedesk.md#request_intake_services) | 依頼の受け付けたサービス | `servicedesk` | 依頼とほかの情報の結び付き | `V91__tie_request_types_to_services.sql` |
| [`request_labels`](physical/servicedesk.md#request_labels) | 依頼のラベル | `servicedesk` | 依頼 | `V41__create_request_labels.sql` |
| [`request_links`](physical/servicedesk.md#request_links) | 依頼の関連 | `servicedesk` | 依頼 | `V25__create_request_links.sql` |
| [`request_participants`](physical/servicedesk.md#request_participants) | 依頼の関係者 | `servicedesk` | 依頼 | `V24__create_request_participants.sql` |
| [`request_services`](physical/itsm.md#request_services) | 依頼の影響するサービス | `itsm` | 影響するサービス | `V54__create_request_services.sql` |
| [`request_tasks`](physical/servicedesk.md#request_tasks) | 依頼のタスク | `servicedesk` | エージェント用フィールドとタスク | `V79__create_request_tasks.sql` |
| [`request_type_fields`](physical/platform.md#request_type_fields) | 依頼タイプのフィールド | `platform` | 依頼タイプとフィールド | `V3__create_service_projects.sql` |
| [`request_type_services`](physical/configuration.md#request_type_services) | 依頼タイプの受け付けるサービス | `configuration` | サービスと契約 | `V91__tie_request_types_to_services.sql` |
| [`request_type_sla_goals`](physical/servicedesk.md#request_type_sla_goals) | 依頼タイプの SLA 目標 | `servicedesk` | SLA | `V60__create_request_type_sla_goals.sql` |
| [`request_type_tasks`](physical/servicedesk.md#request_type_tasks) | 依頼タイプのタスクのひな形 | `servicedesk` | エージェント用フィールドとタスク | `V80__add_task_templates.sql` |
| [`request_type_teams`](physical/platform.md#request_type_teams) | 依頼タイプの担当チーム | `platform` | チーム | `V49__create_request_type_teams.sql` |
| [`request_types`](physical/platform.md#request_types) | 依頼タイプ | `platform` | 依頼タイプとフィールド | `V3__create_service_projects.sql` |
| [`request_webhooks`](physical/platform.md#request_webhooks) | 依頼の Webhook | `platform` | 受付チャネルの設定 | `V34__create_request_webhooks.sql` |
| [`satisfaction_ratings`](physical/servicedesk.md#satisfaction_ratings) | 満足度の評価 | `servicedesk` | 対応の支援 | `V22__create_satisfaction_ratings.sql` |
| [`saved_queue_filters`](physical/servicedesk.md#saved_queue_filters) | 保存フィルター | `servicedesk` | 対応の支援 | `V10__create_saved_queue_filters.sql` |
| [`service_assets`](physical/configuration.md#service_assets) | サービスを支える資産 | `configuration` | 資産 | `V82__create_service_assets.sql` |
| [`service_options`](physical/configuration.md#service_options) | オプション | `configuration` | サービスと契約 | `V93__offer_plans_and_options.sql` |
| [`service_plan_options`](physical/configuration.md#service_plan_options) | プランが含むオプション | `configuration` | サービスと契約 | `V93__offer_plans_and_options.sql` |
| [`service_plans`](physical/configuration.md#service_plans) | プラン | `configuration` | サービスと契約 | `V93__offer_plans_and_options.sql` |
| [`service_projects`](physical/platform.md#service_projects) | サービスプロジェクト | `platform` | サービスプロジェクト | `V3__create_service_projects.sql` |
| [`service_requests`](physical/servicedesk.md#service_requests) | 依頼 | `servicedesk` | 依頼 | `V4__create_service_requests.sql` |
| [`services`](physical/configuration.md#services) | サービス | `configuration` | サービスと契約 | `V53__create_services.sql` |
| [`sign_up_settings`](physical/platform.md#sign_up_settings) | お客様の登録の設定 | `platform` | 利用者と組織 | `V76__add_tenant_name_and_logo.sql` |
| [`sla_metric_goals`](physical/servicedesk.md#sla_metric_goals) | SLA の指標の目標 | `servicedesk` | SLA | `V61__create_sla_metrics.sql` |
| [`sla_metrics`](physical/servicedesk.md#sla_metrics) | SLA の指標 | `servicedesk` | SLA | `V61__create_sla_metrics.sql` |
| [`staff_field_values`](physical/servicedesk.md#staff_field_values) | エージェント用フィールドの値 | `servicedesk` | エージェント用フィールドとタスク | `V50__create_staff_fields.sql` |
| [`staff_fields`](physical/servicedesk.md#staff_fields) | エージェント用フィールド | `servicedesk` | エージェント用フィールドとタスク | `V50__create_staff_fields.sql` |
| [`team_members`](physical/platform.md#team_members) | チームのメンバー | `platform` | チーム | `V47__create_teams.sql` |
| [`teams`](physical/platform.md#teams) | チーム | `platform` | チーム | `V47__create_teams.sql` |
| [`users`](physical/platform.md#users) | 利用者 | `platform` | 利用者と組織 | `V2__create_users.sql` |
| [`webhook_alerts`](physical/integration.md#webhook_alerts) | Webhook のアラート | `integration` | 受付チャネル | `V34__create_request_webhooks.sql` |
| [`work_logs`](physical/analytics.md#work_logs) | 作業時間 | `analytics` | 作業時間 | `V45__create_work_logs.sql` |
| [`workflow_status_approvers`](physical/platform.md#workflow_status_approvers) | ステータスの承認者 | `platform` | ワークフロー | `V13__create_approvals.sql` |
| [`workflow_statuses`](physical/platform.md#workflow_statuses) | ステータス | `platform` | ワークフロー | `V12__create_workflows.sql` |
| [`workflow_transitions`](physical/platform.md#workflow_transitions) | ステータスの遷移 | `platform` | ワークフロー | `V12__create_workflows.sql` |
