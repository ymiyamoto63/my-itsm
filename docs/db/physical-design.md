# 物理設計書

この文書は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は [論理設計書](logical-design.md) から取る。CI はマイグレーションとこの文書が食い違うと失敗する。

| 項目 | 値 |
| --- | --- |
| DBMS | PostgreSQL (`postgres:18.7-alpine`) |
| スキーマ | `public` |
<<<<<<< HEAD
| 最新のマイグレーション | `V89__add_contracts.sql` |
| 表の数 | 77 |
| 列の数 | 399 |
| 外部キーの数 | 131 |
=======
| 最新のマイグレーション | `V88__add_customer_companies.sql` |
| 表の数 | 76 |
| 列の数 | 392 |
| 外部キーの数 | 127 |
>>>>>>> origin/main

## 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`activity_mentions`](#activity_mentions) | メンション | 依頼 | `V44__create_activity_mentions.sql` |
| [`alert_escalations`](#alert_escalations) | アラートのエスカレーション | アラートとオンコール | `V39__create_escalation_steps.sql` |
| [`alert_integrations`](#alert_integrations) | アラートの連携 | アラートとオンコール | `V38__create_alerts.sql` |
| [`alerts`](#alerts) | アラート | アラートとオンコール | `V38__create_alerts.sql` |
| [`announcements`](#announcements) | お知らせ | サービスプロジェクト | `V52__create_announcements.sql` |
| [`api_tokens`](#api_tokens) | API トークン | 利用者と組織 | `V33__create_api_tokens.sql` |
| [`article_feedback`](#article_feedback) | 記事の評価 | ナレッジベース | `V15__create_article_feedback.sql` |
| [`article_thumbnails`](#article_thumbnails) | 記事のサムネイル | ナレッジベース | `V21__create_article_thumbnails.sql` |
| [`articles`](#articles) | 記事 | ナレッジベース | `V14__create_articles.sql` |
| [`asset_relations`](#asset_relations) | 資産の関係 | 資産とサービス | `V81__create_asset_relations.sql` |
| [`asset_types`](#asset_types) | 資産の種類 | 資産とサービス | `V20__create_assets.sql` |
| [`assets`](#assets) | 資産 | 資産とサービス | `V20__create_assets.sql` |
| [`attachments`](#attachments) | 添付ファイル | 依頼 | `V35__create_attachments.sql` |
| [`audit_entries`](#audit_entries) | 監査ログ | 監査ログ | `V31__create_audit_entries.sql` |
| [`automation_rules`](#automation_rules) | 自動化のルール | 自動化 | `V16__create_automation_rules.sql` |
| [`automation_runs`](#automation_runs) | 自動化の実行記録 | 自動化 | `V16__create_automation_rules.sql` |
| [`branding`](#branding) | サービスデスクの設定 | 利用者と組織 | `V86__serve_every_customer_from_one_service_desk.sql` |
| [`change_records`](#change_records) | 変更の記録 | 依頼 | `V69__add_change_records.sql` |
<<<<<<< HEAD
| [`contracts`](#contracts) | 契約 | 資産とサービス | `V89__add_contracts.sql` |
=======
>>>>>>> origin/main
| [`customer_companies`](#customer_companies) | 顧客企業 | 利用者と組織 | `V88__add_customer_companies.sql` |
| [`customer_notice_templates`](#customer_notice_templates) | お客様への通知のひな形 | お客様への連絡と定型文 | `V26__create_customer_notice_templates.sql` |
| [`escalation_steps`](#escalation_steps) | エスカレーションの手順 | アラートとオンコール | `V39__create_escalation_steps.sql` |
| [`logos`](#logos) | ロゴ | 利用者と組織 | `V86__serve_every_customer_from_one_service_desk.sql` |
| [`major_incidents`](#major_incidents) | 重大インシデント | 依頼 | `V55__create_major_incidents.sql` |
| [`on_call_members`](#on_call_members) | オンコールのメンバー | アラートとオンコール | `V37__create_on_call_rotations.sql` |
| [`on_call_overrides`](#on_call_overrides) | オンコールの代わり | アラートとオンコール | `V37__create_on_call_rotations.sql` |
| [`on_call_rotations`](#on_call_rotations) | オンコールのローテーション | アラートとオンコール | `V37__create_on_call_rotations.sql` |
| [`organization_members`](#organization_members) | 組織のメンバー | 利用者と組織 | `V11__create_organizations.sql` |
| [`organizations`](#organizations) | 組織 | 利用者と組織 | `V11__create_organizations.sql` |
| [`password_setup_tokens`](#password_setup_tokens) | パスワード設定トークン | 利用者と組織 | `V29__add_account_management.sql` |
| [`problem_records`](#problem_records) | 問題の記録 | 依頼 | `V66__create_problem_records.sql` |
| [`project_agents`](#project_agents) | プロジェクトのエージェント | サービスプロジェクト | `V63__add_project_agents.sql` |
| [`project_calendars`](#project_calendars) | 営業カレンダー | 営業時間と SLA | `V7__create_business_calendars.sql` |
| [`project_email_channels`](#project_email_channels) | メールの受付窓口 | 受付チャネル | `V9__create_email_channels.sql` |
| [`project_holidays`](#project_holidays) | 祝日 | 営業時間と SLA | `V7__create_business_calendars.sql` |
| [`project_portal_customers`](#project_portal_customers) | ポータルに招待したお客様 | サービスプロジェクト | `V62__add_portal_access.sql` |
| [`project_portal_organizations`](#project_portal_organizations) | ポータルに招待した組織 | サービスプロジェクト | `V62__add_portal_access.sql` |
| [`project_sla_goals`](#project_sla_goals) | プロジェクトの SLA 目標 | 営業時間と SLA | `V8__create_sla_goals.sql` |
| [`project_working_hours`](#project_working_hours) | 営業時間 | 営業時間と SLA | `V7__create_business_calendars.sql` |
| [`received_mails`](#received_mails) | 受信済みのメール | 受付チャネル | `V9__create_email_channels.sql` |
| [`reply_templates`](#reply_templates) | 返信の定型文 | お客様への連絡と定型文 | `V43__create_reply_templates.sql` |
| [`request_activity`](#request_activity) | 依頼の履歴 | 依頼 | `V5__add_request_handling.sql` |
| [`request_approval_approvers`](#request_approval_approvers) | 依頼の承認者 | ワークフローと承認 | `V13__create_approvals.sql` |
| [`request_approvals`](#request_approvals) | 依頼の承認 | ワークフローと承認 | `V13__create_approvals.sql` |
| [`request_articles`](#request_articles) | 依頼から作った記事 | ナレッジベース | `V85__create_request_articles.sql` |
| [`request_assessments`](#request_assessments) | 依頼の影響度と緊急度 | 依頼 | `V83__create_request_assessments.sql` |
| [`request_assets`](#request_assets) | 依頼の資産 | 資産とサービス | `V20__create_assets.sql` |
| [`request_labels`](#request_labels) | 依頼のラベル | 依頼 | `V41__create_request_labels.sql` |
| [`request_links`](#request_links) | 依頼の関連 | 依頼 | `V25__create_request_links.sql` |
| [`request_participants`](#request_participants) | 依頼の関係者 | 依頼 | `V24__create_request_participants.sql` |
| [`request_services`](#request_services) | 依頼の影響するサービス | 資産とサービス | `V54__create_request_services.sql` |
| [`request_tasks`](#request_tasks) | 依頼のタスク | 依頼 | `V79__create_request_tasks.sql` |
| [`request_type_fields`](#request_type_fields) | 依頼タイプのフィールド | 依頼タイプとフィールド | `V3__create_service_projects.sql` |
| [`request_type_sla_goals`](#request_type_sla_goals) | 依頼タイプの SLA 目標 | 営業時間と SLA | `V60__create_request_type_sla_goals.sql` |
| [`request_type_tasks`](#request_type_tasks) | 依頼タイプのタスクのひな形 | 依頼タイプとフィールド | `V80__add_task_templates.sql` |
| [`request_type_teams`](#request_type_teams) | 依頼タイプの担当チーム | チーム | `V49__create_request_type_teams.sql` |
| [`request_types`](#request_types) | 依頼タイプ | 依頼タイプとフィールド | `V3__create_service_projects.sql` |
| [`request_webhooks`](#request_webhooks) | 依頼の Webhook | 受付チャネル | `V34__create_request_webhooks.sql` |
| [`satisfaction_ratings`](#satisfaction_ratings) | 満足度の評価 | 依頼 | `V22__create_satisfaction_ratings.sql` |
| [`saved_queue_filters`](#saved_queue_filters) | 保存フィルター | キューの保存フィルター | `V10__create_saved_queue_filters.sql` |
| [`service_assets`](#service_assets) | サービスを支える資産 | 資産とサービス | `V82__create_service_assets.sql` |
| [`service_projects`](#service_projects) | サービスプロジェクト | サービスプロジェクト | `V3__create_service_projects.sql` |
| [`service_requests`](#service_requests) | 依頼 | 依頼 | `V4__create_service_requests.sql` |
| [`services`](#services) | サービス | 資産とサービス | `V53__create_services.sql` |
| [`sign_up_settings`](#sign_up_settings) | お客様の登録の設定 | 利用者と組織 | `V76__add_tenant_name_and_logo.sql` |
| [`sla_metric_goals`](#sla_metric_goals) | SLA の指標の目標 | 営業時間と SLA | `V61__create_sla_metrics.sql` |
| [`sla_metrics`](#sla_metrics) | SLA の指標 | 営業時間と SLA | `V61__create_sla_metrics.sql` |
| [`staff_field_values`](#staff_field_values) | エージェント用フィールドの値 | 依頼 | `V50__create_staff_fields.sql` |
| [`staff_fields`](#staff_fields) | エージェント用フィールド | 依頼タイプとフィールド | `V50__create_staff_fields.sql` |
| [`team_members`](#team_members) | チームのメンバー | チーム | `V47__create_teams.sql` |
| [`teams`](#teams) | チーム | チーム | `V47__create_teams.sql` |
| [`users`](#users) | 利用者 | 利用者と組織 | `V2__create_users.sql` |
| [`webhook_alerts`](#webhook_alerts) | Webhook のアラート | 受付チャネル | `V34__create_request_webhooks.sql` |
| [`work_logs`](#work_logs) | 作業時間 | 依頼 | `V45__create_work_logs.sql` |
| [`workflow_status_approvers`](#workflow_status_approvers) | ステータスの承認者 | ワークフローと承認 | `V13__create_approvals.sql` |
| [`workflow_statuses`](#workflow_statuses) | ステータス | ワークフローと承認 | `V12__create_workflows.sql` |
| [`workflow_transitions`](#workflow_transitions) | ステータスの遷移 | ワークフローと承認 | `V12__create_workflows.sql` |

## 利用者と組織

### users

論理名: 利用者 / 主題領域: 利用者と組織 / 作成したマイグレーション: `V2__create_users.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 利用者 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `email` | メールアドレス | `text` | NOT NULL |  |  |
| 3 | `display_name` | 表示名 | `text` | NOT NULL |  |  |
| 4 | `password_hash` | パスワードのハッシュ | `text` | NULL |  |  |
| 5 | `role` | 役割 | `text` | NOT NULL |  |  |
| 6 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 7 | `deactivated_at` | 無効にした日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `users_email_is_lowercase` | 検査 | `CHECK ((email = lower(email)))` |
| `users_role_is_known` | 検査 | `CHECK ((role = ANY (ARRAY['CUSTOMER'::text, 'AGENT'::text, 'ADMIN'::text])))` |
| `users_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `users_email_key` | 一意 |  | `btree (email)` |
| `users_pkey` | 一意 | 制約 | `btree (id)` |

### password_setup_tokens

論理名: パスワード設定トークン / 主題領域: 利用者と組織 / 作成したマイグレーション: `V29__add_account_management.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `token_hash` | トークンのハッシュ | `text` | NOT NULL |  | PK |
| 2 | `user_id` | 利用者 | `uuid` | NOT NULL |  | FK |
| 3 | `expires_at` | 有効期限 | `timestamp with time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `password_setup_tokens_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `password_setup_tokens_pkey` | 主キー | `PRIMARY KEY (token_hash)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `password_setup_tokens_pkey` | 一意 | 制約 | `btree (token_hash)` |
| `password_setup_tokens_user_id_idx` |  |  | `btree (user_id)` |

### api_tokens

論理名: API トークン / 主題領域: 利用者と組織 / 作成したマイグレーション: `V33__create_api_tokens.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | API トークン ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `user_id` | 利用者 | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `token_hash` | トークンのハッシュ | `text` | NOT NULL |  | UQ |
| 5 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 6 | `last_used_at` | 最後に使った日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `api_tokens_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `api_tokens_pkey` | 主キー | `PRIMARY KEY (id)` |
| `api_tokens_token_hash_key` | 一意 | `UNIQUE (token_hash)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `api_tokens_pkey` | 一意 | 制約 | `btree (id)` |
| `api_tokens_token_hash_key` | 一意 | 制約 | `btree (token_hash)` |
| `api_tokens_user_id_idx` |  |  | `btree (user_id)` |

### customer_companies

論理名: 顧客企業 / 主題領域: 利用者と組織 / 作成したマイグレーション: `V88__add_customer_companies.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 顧客企業 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `name` | 企業名 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `customer_companies_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `customer_companies_name_key` | 一意 |  | `btree (lower(name))` |
| `customer_companies_pkey` | 一意 | 制約 | `btree (id)` |

### organizations

論理名: 組織 / 主題領域: 利用者と組織 / 作成したマイグレーション: `V11__create_organizations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 組織 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `name` | 組織名 | `text` | NOT NULL |  |  |
| 3 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 4 | `company_id` | 顧客企業 | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `organizations_company_id_fkey` | 外部キー | `FOREIGN KEY (company_id) REFERENCES customer_companies(id)` |
| `organizations_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `organizations_company` |  |  | `btree (company_id)` |
| `organizations_name_key` | 一意 |  | `btree (lower(name))` |
| `organizations_pkey` | 一意 | 制約 | `btree (id)` |

### organization_members

論理名: 組織のメンバー / 主題領域: 利用者と組織 / 作成したマイグレーション: `V11__create_organizations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `organization_id` | 組織 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 利用者 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `organization_members_organization_id_fkey` | 外部キー | `FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE` |
| `organization_members_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `organization_members_pkey` | 主キー | `PRIMARY KEY (organization_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `organization_members_pkey` | 一意 | 制約 | `btree (organization_id, user_id)` |
| `organization_members_user_id_idx` |  |  | `btree (user_id)` |

### sign_up_settings

論理名: お客様の登録の設定 / 主題領域: 利用者と組織 / 作成したマイグレーション: `V76__add_tenant_name_and_logo.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `customer_sign_up` | お客様の自己登録 | `boolean` | NOT NULL | `false` |  |
| 2 | `id` | 行の印 | `boolean` | NOT NULL | `true` | PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `sign_up_settings_has_one_row` | 検査 | `CHECK (id)` |
| `sign_up_settings_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `sign_up_settings_pkey` | 一意 | 制約 | `btree (id)` |

### branding

論理名: サービスデスクの設定 / 主題領域: 利用者と組織 / 作成したマイグレーション: `V86__serve_every_customer_from_one_service_desk.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 行の印 | `boolean` | NOT NULL | `true` | PK |
| 2 | `name` | 名前 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `branding_has_one_row` | 検査 | `CHECK (id)` |
| `branding_name_is_not_blank` | 検査 | `CHECK ((btrim(name) <> ''::text))` |
| `branding_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `branding_pkey` | 一意 | 制約 | `btree (id)` |

### logos

論理名: ロゴ / 主題領域: 利用者と組織 / 作成したマイグレーション: `V86__serve_every_customer_from_one_service_desk.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 行の印 | `boolean` | NOT NULL | `true` | PK |
| 2 | `image` | 画像 | `bytea` | NOT NULL |  |  |
| 3 | `updated_at` | 更新日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `logos_has_one_row` | 検査 | `CHECK (id)` |
| `logos_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `logos_pkey` | 一意 | 制約 | `btree (id)` |

## サービスプロジェクト

### service_projects

論理名: サービスプロジェクト / 主題領域: サービスプロジェクト / 作成したマイグレーション: `V3__create_service_projects.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | プロジェクト ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `key` | キー | `text` | NOT NULL |  |  |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `description` | 説明 | `text` | NOT NULL | `''::text` |  |
| 5 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 6 | `request_counter` | 依頼の採番カウンター | `integer` | NOT NULL | `0` |  |
| 7 | `portal_greeting` | ポータルの挨拶文 | `text` | NOT NULL | `''::text` |  |
| 8 | `portal_color` | ポータルの色 | `text` | NOT NULL | `'BLUE'::text` |  |
| 9 | `portal_access` | ポータルの利用範囲 | `text` | NOT NULL | `'EVERYONE'::text` |  |
| 10 | `agent_access` | エージェントの利用範囲 | `text` | NOT NULL | `'ALL_AGENTS'::text` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `service_projects_agent_access_is_known` | 検査 | `CHECK ((agent_access = ANY (ARRAY['ALL_AGENTS'::text, 'LISTED'::text])))` |
| `service_projects_key_shape` | 検査 | `CHECK ((key ~ '^[A-Z][A-Z0-9]{1,9}$'::text))` |
| `service_projects_portal_access_is_known` | 検査 | `CHECK ((portal_access = ANY (ARRAY['EVERYONE'::text, 'INVITED'::text])))` |
| `service_projects_portal_color_is_known` | 検査 | `CHECK ((portal_color = ANY (ARRAY['BLUE'::text, 'TEAL'::text, 'GREEN'::text, 'VIOLET'::text, 'ROSE'::text, 'AMBER'::text])))` |
| `service_projects_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `service_projects_key_key` | 一意 |  | `btree (key)` |
| `service_projects_pkey` | 一意 | 制約 | `btree (id)` |

### project_agents

論理名: プロジェクトのエージェント / 主題領域: サービスプロジェクト / 作成したマイグレーション: `V63__add_project_agents.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | エージェント | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `project_agents_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `project_agents_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `project_agents_pkey` | 主キー | `PRIMARY KEY (project_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `project_agents_pkey` | 一意 | 制約 | `btree (project_id, user_id)` |
| `project_agents_user_id_idx` |  |  | `btree (user_id)` |

### project_portal_customers

論理名: ポータルに招待したお客様 / 主題領域: サービスプロジェクト / 作成したマイグレーション: `V62__add_portal_access.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | お客様 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `project_portal_customers_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `project_portal_customers_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `project_portal_customers_pkey` | 主キー | `PRIMARY KEY (project_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `project_portal_customers_pkey` | 一意 | 制約 | `btree (project_id, user_id)` |
| `project_portal_customers_user_id_idx` |  |  | `btree (user_id)` |

### project_portal_organizations

論理名: ポータルに招待した組織 / 主題領域: サービスプロジェクト / 作成したマイグレーション: `V62__add_portal_access.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `organization_id` | 組織 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `project_portal_organizations_organization_id_fkey` | 外部キー | `FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE` |
| `project_portal_organizations_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `project_portal_organizations_pkey` | 主キー | `PRIMARY KEY (project_id, organization_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `project_portal_organizations_organization_id_idx` |  |  | `btree (organization_id)` |
| `project_portal_organizations_pkey` | 一意 | 制約 | `btree (project_id, organization_id)` |

### announcements

論理名: お知らせ / 主題領域: サービスプロジェクト / 作成したマイグレーション: `V52__create_announcements.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | お知らせ ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NULL |  | FK |
| 3 | `title` | 題名 | `text` | NOT NULL |  |  |
| 4 | `body` | 本文 | `text` | NOT NULL |  |  |
| 5 | `tone` | 種類 | `text` | NOT NULL |  |  |
| 6 | `starts_at` | 表示の開始日時 | `timestamp with time zone` | NOT NULL |  |  |
| 7 | `ends_at` | 表示の終了日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `announcements_ends_after_start` | 検査 | `CHECK (((ends_at IS NULL) OR (ends_at > starts_at)))` |
| `announcements_tone_is_known` | 検査 | `CHECK ((tone = ANY (ARRAY['INFO'::text, 'MAINTENANCE'::text, 'OUTAGE'::text])))` |
| `announcements_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `announcements_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `announcements_pkey` | 一意 | 制約 | `btree (id)` |
| `announcements_project_id_idx` |  |  | `btree (project_id)` |

## 依頼タイプとフィールド

### request_types

論理名: 依頼タイプ / 主題領域: 依頼タイプとフィールド / 作成したマイグレーション: `V3__create_service_projects.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 依頼タイプ ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `description` | 説明 | `text` | NOT NULL | `''::text` |  |
| 5 | `position` | 表示順 | `integer` | NOT NULL |  |  |
| 6 | `work_category` | 作業の分類 | `text` | NOT NULL | `'SERVICE_REQUEST'::text` |  |
| 7 | `group_name` | グループ名 | `text` | NOT NULL | `''::text` |  |
| 8 | `standard_change` | 標準の変更 | `boolean` | NOT NULL | `false` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_types_standard_change_is_a_change` | 検査 | `CHECK (((NOT standard_change) OR (work_category = 'CHANGE'::text)))` |
| `request_types_work_category_is_known` | 検査 | `CHECK ((work_category = ANY (ARRAY['SERVICE_REQUEST'::text, 'INCIDENT'::text, 'PROBLEM'::text, 'CHANGE'::text])))` |
| `request_types_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `request_types_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_types_id_project_key` | 一意 |  | `btree (id, project_id)` |
| `request_types_pkey` | 一意 | 制約 | `btree (id)` |
| `request_types_project_name_key` | 一意 |  | `btree (project_id, name)` |

### request_type_fields

論理名: 依頼タイプのフィールド / 主題領域: 依頼タイプとフィールド / 作成したマイグレーション: `V3__create_service_projects.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | フィールド ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `request_type_id` | 依頼タイプ | `uuid` | NOT NULL |  | FK |
| 3 | `label` | ラベル | `text` | NOT NULL |  |  |
| 4 | `kind` | 種類 | `text` | NOT NULL |  |  |
| 5 | `required` | 必須 | `boolean` | NOT NULL |  |  |
| 6 | `options` | 選択肢 | `text[]` | NOT NULL | `'{}'::text[]` |  |
| 7 | `position` | 表示順 | `integer` | NOT NULL |  |  |
| 8 | `shown_when_position` | 表示条件のフィールド | `integer` | NULL |  |  |
| 9 | `shown_when_option` | 表示条件の選択肢 | `text` | NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_type_fields_condition_is_whole` | 検査 | `CHECK (((shown_when_position IS NULL) = (shown_when_option IS NULL)))` |
| `request_type_fields_condition_looks_back` | 検査 | `CHECK (((shown_when_position IS NULL) OR ((shown_when_position >= 0) AND (shown_when_position < "position"))))` |
| `request_type_fields_kind_is_known` | 検査 | `CHECK ((kind = ANY (ARRAY['SHORT_TEXT'::text, 'LONG_TEXT'::text, 'SELECT'::text, 'MULTI_SELECT'::text, 'DATE'::text, 'NUMBER'::text, 'CHECKBOX'::text, 'USER'::text])))` |
| `request_type_fields_options_only_for_select` | 検査 | `CHECK (((kind = ANY (ARRAY['SELECT'::text, 'MULTI_SELECT'::text])) = (cardinality(options) > 0)))` |
| `request_type_fields_request_type_id_fkey` | 外部キー | `FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE` |
| `request_type_fields_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_type_fields_pkey` | 一意 | 制約 | `btree (id)` |
| `request_type_fields_request_type_id` |  |  | `btree (request_type_id, "position")` |

### request_type_tasks

論理名: 依頼タイプのタスクのひな形 / 主題領域: 依頼タイプとフィールド / 作成したマイグレーション: `V80__add_task_templates.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | ひな形 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `request_type_id` | 依頼タイプ | `uuid` | NOT NULL |  | FK, UQ |
| 3 | `position` | 表示順 | `integer` | NOT NULL |  | UQ |
| 4 | `title` | タイトル | `text` | NOT NULL |  |  |
| 5 | `team_id` | チーム | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_type_tasks_title_is_not_blank` | 検査 | `CHECK ((btrim(title) <> ''::text))` |
| `request_type_tasks_request_type_id_fkey` | 外部キー | `FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE` |
| `request_type_tasks_team_id_fkey` | 外部キー | `FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE SET NULL (team_id)` |
| `request_type_tasks_pkey` | 主キー | `PRIMARY KEY (id)` |
| `request_type_tasks_request_type_id_position_key` | 一意 | `UNIQUE (request_type_id, "position")` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_type_tasks_pkey` | 一意 | 制約 | `btree (id)` |
| `request_type_tasks_request_type_id_position_key` | 一意 | 制約 | `btree (request_type_id, "position")` |
| `request_type_tasks_team_id_idx` |  |  | `btree (team_id)` |

### staff_fields

論理名: エージェント用フィールド / 主題領域: 依頼タイプとフィールド / 作成したマイグレーション: `V50__create_staff_fields.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | フィールド ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, UQ |
| 3 | `label` | ラベル | `text` | NOT NULL |  | UQ |
| 4 | `kind` | 種類 | `text` | NOT NULL |  |  |
| 5 | `options` | 選択肢 | `text[]` | NOT NULL | `'{}'::text[]` |  |
| 6 | `position` | 表示順 | `integer` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `staff_fields_kind_is_known` | 検査 | `CHECK ((kind = ANY (ARRAY['SHORT_TEXT'::text, 'LONG_TEXT'::text, 'SELECT'::text, 'MULTI_SELECT'::text, 'DATE'::text, 'NUMBER'::text, 'CHECKBOX'::text, 'USER'::text])))` |
| `staff_fields_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `staff_fields_pkey` | 主キー | `PRIMARY KEY (id)` |
| `staff_fields_project_id_label_key` | 一意 | `UNIQUE (project_id, label) DEFERRABLE INITIALLY DEFERRED` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `staff_fields_pkey` | 一意 | 制約 | `btree (id)` |
| `staff_fields_project_id_label_key` | 一意 | 制約 | `btree (project_id, label)` |

## ワークフローと承認

### workflow_statuses

論理名: ステータス / 主題領域: ワークフローと承認 / 作成したマイグレーション: `V12__create_workflows.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | ステータス ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `category` | 分類 | `text` | NOT NULL |  |  |
| 5 | `position` | 表示順 | `integer` | NOT NULL |  |  |
| 6 | `initial` | 初期ステータス | `boolean` | NOT NULL | `false` |  |
| 7 | `approved_status_id` | 承認したときのステータス | `uuid` | NULL |  | FK |
| 8 | `declined_status_id` | 却下したときのステータス | `uuid` | NULL |  | FK |
| 9 | `approval_scope` | 承認の対象 | `text` | NOT NULL | `'EVERY_REQUEST'::text` |  |
| 10 | `approvals_needed` | 必要な承認の数 | `integer` | NOT NULL | `1` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `workflow_statuses_approval_has_both_outcomes` | 検査 | `CHECK (((approved_status_id IS NULL) = (declined_status_id IS NULL)))` |
| `workflow_statuses_approval_moves_on` | 検査 | `CHECK (((approved_status_id <> id) AND (declined_status_id <> id)))` |
| `workflow_statuses_approval_scope_is_known` | 検査 | `CHECK ((approval_scope = ANY (ARRAY['EVERY_REQUEST'::text, 'HIGH_RISK_CHANGES'::text])))` |
| `workflow_statuses_approvals_needed_in_range` | 検査 | `CHECK (((approvals_needed >= 1) AND (approvals_needed <= 10)))` |
| `workflow_statuses_category_is_known` | 検査 | `CHECK ((category = ANY (ARRAY['WAITING_FOR_SUPPORT'::text, 'IN_PROGRESS'::text, 'WAITING_FOR_CUSTOMER'::text, 'RESOLVED'::text, 'CLOSED'::text])))` |
| `workflow_statuses_initial_waits_for_support` | 検査 | `CHECK (((NOT initial) OR (category = 'WAITING_FOR_SUPPORT'::text)))` |
| `workflow_statuses_approved_in_same_project` | 外部キー | `FOREIGN KEY (approved_status_id, project_id) REFERENCES workflow_statuses(id, project_id)` |
| `workflow_statuses_declined_in_same_project` | 外部キー | `FOREIGN KEY (declined_status_id, project_id) REFERENCES workflow_statuses(id, project_id)` |
| `workflow_statuses_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `workflow_statuses_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `workflow_statuses_approved_in_same_project_idx` |  |  | `btree (approved_status_id, project_id)` |
| `workflow_statuses_declined_in_same_project_idx` |  |  | `btree (declined_status_id, project_id)` |
| `workflow_statuses_id_project_key` | 一意 | 制約 | `btree (id, project_id)` |
| `workflow_statuses_initial_key` | 一意 |  | `btree (project_id) WHERE initial` |
| `workflow_statuses_name_key` | 一意 |  | `btree (project_id, lower(name))` |
| `workflow_statuses_pkey` | 一意 | 制約 | `btree (id)` |

### workflow_transitions

論理名: ステータスの遷移 / 主題領域: ワークフローと承認 / 作成したマイグレーション: `V12__create_workflows.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK |
| 2 | `from_status_id` | 遷移元 | `uuid` | NOT NULL |  | FK, PK |
| 3 | `to_status_id` | 遷移先 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `workflow_transitions_move_somewhere` | 検査 | `CHECK ((from_status_id <> to_status_id))` |
| `workflow_transitions_from_status_id_project_id_fkey` | 外部キー | `FOREIGN KEY (from_status_id, project_id) REFERENCES workflow_statuses(id, project_id) ON DELETE CASCADE` |
| `workflow_transitions_to_status_id_project_id_fkey` | 外部キー | `FOREIGN KEY (to_status_id, project_id) REFERENCES workflow_statuses(id, project_id) ON DELETE CASCADE` |
| `workflow_transitions_pkey` | 主キー | `PRIMARY KEY (from_status_id, to_status_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `workflow_transitions_from_status_id_project_id_idx` |  |  | `btree (from_status_id, project_id)` |
| `workflow_transitions_pkey` | 一意 | 制約 | `btree (from_status_id, to_status_id)` |
| `workflow_transitions_project` |  |  | `btree (project_id)` |
| `workflow_transitions_to_status_id_project_id_idx` |  |  | `btree (to_status_id, project_id)` |

### workflow_status_approvers

論理名: ステータスの承認者 / 主題領域: ワークフローと承認 / 作成したマイグレーション: `V13__create_approvals.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `status_id` | ステータス | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 承認者 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `workflow_status_approvers_status_id_fkey` | 外部キー | `FOREIGN KEY (status_id) REFERENCES workflow_statuses(id) ON DELETE CASCADE` |
| `workflow_status_approvers_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `workflow_status_approvers_pkey` | 主キー | `PRIMARY KEY (status_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `workflow_status_approvers_pkey` | 一意 | 制約 | `btree (status_id, user_id)` |
| `workflow_status_approvers_user_id_idx` |  |  | `btree (user_id)` |

### request_approvals

論理名: 依頼の承認 / 主題領域: ワークフローと承認 / 作成したマイグレーション: `V13__create_approvals.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 承認 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |
| 3 | `status_id` | 承認を待つステータス | `uuid` | NOT NULL |  | FK |
| 4 | `approved_status_id` | 承認したときのステータス | `uuid` | NOT NULL |  | FK |
| 5 | `declined_status_id` | 却下したときのステータス | `uuid` | NOT NULL |  | FK |
| 6 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 7 | `approvals_needed` | 必要な承認の数 | `integer` | NOT NULL | `1` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_approvals_approvals_needed_in_range` | 検査 | `CHECK (((approvals_needed >= 1) AND (approvals_needed <= 10)))` |
| `request_approvals_approved_status_id_fkey` | 外部キー | `FOREIGN KEY (approved_status_id) REFERENCES workflow_statuses(id) ON DELETE CASCADE` |
| `request_approvals_declined_status_id_fkey` | 外部キー | `FOREIGN KEY (declined_status_id) REFERENCES workflow_statuses(id) ON DELETE CASCADE` |
| `request_approvals_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_approvals_status_id_fkey` | 外部キー | `FOREIGN KEY (status_id) REFERENCES workflow_statuses(id) ON DELETE CASCADE` |
| `request_approvals_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_approvals_approved_status_id_idx` |  |  | `btree (approved_status_id)` |
| `request_approvals_declined_status_id_idx` |  |  | `btree (declined_status_id)` |
| `request_approvals_one_per_request` | 一意 |  | `btree (request_id)` |
| `request_approvals_pkey` | 一意 | 制約 | `btree (id)` |
| `request_approvals_status_id_idx` |  |  | `btree (status_id)` |

### request_approval_approvers

論理名: 依頼の承認者 / 主題領域: ワークフローと承認 / 作成したマイグレーション: `V13__create_approvals.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `approval_id` | 承認 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 承認者 | `uuid` | NOT NULL |  | FK, PK |
| 3 | `approved_at` | 承認日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_approval_approvers_approval_id_fkey` | 外部キー | `FOREIGN KEY (approval_id) REFERENCES request_approvals(id) ON DELETE CASCADE` |
| `request_approval_approvers_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `request_approval_approvers_pkey` | 主キー | `PRIMARY KEY (approval_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_approval_approvers_pkey` | 一意 | 制約 | `btree (approval_id, user_id)` |
| `request_approval_approvers_user_id_idx` |  |  | `btree (user_id)` |

## 依頼

### service_requests

論理名: 依頼 / 主題領域: 依頼 / 作成したマイグレーション: `V4__create_service_requests.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 依頼 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK |
| 3 | `number` | 番号 | `integer` | NOT NULL |  |  |
| 4 | `request_type_id` | 依頼タイプ | `uuid` | NULL |  | FK |
| 5 | `request_type_name` | 依頼タイプ名 | `text` | NOT NULL |  |  |
| 6 | `summary` | 要約 | `text` | NOT NULL |  |  |
| 7 | `details` | 詳細 | `text` | NOT NULL | `''::text` |  |
| 8 | `answers` | 回答 | `jsonb` | NOT NULL | `'[]'::jsonb` |  |
| 9 | `reporter_id` | 報告者 | `uuid` | NOT NULL |  | FK |
| 10 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 11 | `priority` | 優先度 | `text` | NOT NULL | `'MEDIUM'::text` |  |
| 12 | `assignee_id` | 担当者 | `uuid` | NULL |  | FK |
| 13 | `updated_at` | 更新日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 14 | `shared_with` | 共有先の組織 | `uuid` | NULL |  | FK |
| 15 | `status_id` | ステータス | `uuid` | NOT NULL |  | FK |
| 16 | `work_category` | 作業の分類 | `text` | NOT NULL | `'SERVICE_REQUEST'::text` |  |
| 17 | `problem_id` | 原因の問題 | `uuid` | NULL |  | FK |
| 18 | `change_risk` | 変更のリスク | `text` | NULL |  |  |
| 19 | `planned_start` | 変更の開始予定 | `timestamp with time zone` | NULL |  |  |
| 20 | `planned_end` | 変更の終了予定 | `timestamp with time zone` | NULL |  |  |
| 21 | `team_id` | 担当チーム | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `service_requests_answers_is_array` | 検査 | `CHECK ((jsonb_typeof(answers) = 'array'::text))` |
| `service_requests_change_ends_after_it_starts` | 検査 | `CHECK ((planned_end > planned_start))` |
| `service_requests_change_plan_is_whole` | 検査 | `CHECK ((((change_risk IS NULL) = (planned_start IS NULL)) AND ((planned_start IS NULL) = (planned_end IS NULL))))` |
| `service_requests_change_risk_is_known` | 検査 | `CHECK ((change_risk = ANY (ARRAY['LOW'::text, 'MEDIUM'::text, 'HIGH'::text])))` |
| `service_requests_number_is_positive` | 検査 | `CHECK ((number > 0))` |
| `service_requests_only_changes_are_planned` | 検査 | `CHECK (((change_risk IS NULL) OR (work_category = 'CHANGE'::text)))` |
| `service_requests_only_incidents_have_a_problem` | 検査 | `CHECK (((problem_id IS NULL) OR ((work_category = 'INCIDENT'::text) AND (problem_id <> id))))` |
| `service_requests_priority_is_known` | 検査 | `CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text])))` |
| `service_requests_work_category_is_known` | 検査 | `CHECK ((work_category = ANY (ARRAY['SERVICE_REQUEST'::text, 'INCIDENT'::text, 'PROBLEM'::text, 'CHANGE'::text])))` |
| `service_requests_assignee_id_fkey` | 外部キー | `FOREIGN KEY (assignee_id) REFERENCES users(id)` |
| `service_requests_problem_id_fkey` | 外部キー | `FOREIGN KEY (problem_id) REFERENCES service_requests(id) ON DELETE SET NULL (problem_id)` |
| `service_requests_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id)` |
| `service_requests_reporter_id_fkey` | 外部キー | `FOREIGN KEY (reporter_id) REFERENCES users(id)` |
| `service_requests_request_type_in_same_project` | 外部キー | `FOREIGN KEY (request_type_id, project_id) REFERENCES request_types(id, project_id) ON DELETE SET NULL (request_type_id)` |
| `service_requests_shared_with_fkey` | 外部キー | `FOREIGN KEY (shared_with) REFERENCES organizations(id) ON DELETE SET NULL (shared_with)` |
| `service_requests_status_in_same_project` | 外部キー | `FOREIGN KEY (status_id, project_id) REFERENCES workflow_statuses(id, project_id)` |
| `service_requests_team_id_fkey` | 外部キー | `FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE SET NULL (team_id)` |
| `service_requests_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `service_requests_assignee` |  |  | `btree (assignee_id, updated_at DESC)` |
| `service_requests_pkey` | 一意 | 制約 | `btree (id)` |
| `service_requests_planned_start` |  |  | `btree (planned_start) WHERE (planned_start IS NOT NULL)` |
| `service_requests_problem_id_idx` |  |  | `btree (problem_id)` |
| `service_requests_project_number_key` | 一意 |  | `btree (project_id, number)` |
| `service_requests_reporter` |  |  | `btree (reporter_id, created_at DESC)` |
| `service_requests_request_type_in_same_project_idx` |  |  | `btree (request_type_id, project_id)` |
| `service_requests_shared_with` |  |  | `btree (shared_with, updated_at DESC)` |
| `service_requests_status` |  |  | `btree (status_id, project_id, updated_at DESC)` |
| `service_requests_team_id_idx` |  |  | `btree (team_id)` |

### request_activity

論理名: 依頼の履歴 / 主題領域: 依頼 / 作成したマイグレーション: `V5__add_request_handling.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 履歴 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |
| 3 | `actor_id` | 操作した人 | `uuid` | NULL |  | FK |
| 4 | `kind` | 種類 | `text` | NOT NULL |  |  |
| 5 | `from_value` | 変更前の値 | `text` | NULL |  |  |
| 6 | `to_value` | 変更後の値 | `text` | NULL |  |  |
| 7 | `body` | 本文 | `text` | NULL |  |  |
| 8 | `internal` | 社内メモ | `boolean` | NOT NULL | `false` |  |
| 9 | `created_at` | 日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 10 | `from_user_id` | 変更前の利用者 | `uuid` | NULL |  | FK |
| 11 | `to_user_id` | 変更後の利用者 | `uuid` | NULL |  | FK |
| 12 | `from_name` | 変更前の名前 | `text` | NULL |  |  |
| 13 | `to_name` | 変更後の名前 | `text` | NULL |  |  |
| 14 | `rule_name` | 自動化のルール名 | `text` | NULL |  |  |
| 15 | `edited_at` | 編集日時 | `timestamp with time zone` | NULL |  |  |
| 16 | `deleted` | 削除済み | `boolean` | NOT NULL | `false` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_activity_comment_has_body` | 検査 | `CHECK (((kind = 'COMMENTED'::text) = (body IS NOT NULL)))` |
| `request_activity_deleted_comments_are_empty` | 検査 | `CHECK (((NOT deleted) OR (body = ''::text)))` |
| `request_activity_has_one_actor` | 検査 | `CHECK (((actor_id IS NULL) <> (rule_name IS NULL)))` |
| `request_activity_kind_is_known` | 検査 | `CHECK ((kind = ANY (ARRAY['STATUS_CHANGED'::text, 'ASSIGNEE_CHANGED'::text, 'PRIORITY_CHANGED'::text, 'COMMENTED'::text, 'APPROVAL_DECIDED'::text, 'PROBLEM_LINKED'::text, 'CHANGE_PLANNED'::text, 'LABELS_CHANGED'::text, 'TEAM_CHANGED'::text])))` |
| `request_activity_names_fit_the_kind` | 検査 | `CHECK ( CASE kind WHEN 'STATUS_CHANGED'::text THEN ((from_name IS NOT NULL) AND (to_name IS NOT NULL)) WHEN 'TEAM_CHANGED'::text THEN true ELSE ((from_name IS NULL) AND (to_name IS NULL)) END)` |
| `request_activity_only_comments_are_internal` | 検査 | `CHECK (((kind = 'COMMENTED'::text) OR (NOT internal)))` |
| `request_activity_only_comments_change` | 検査 | `CHECK (((kind = 'COMMENTED'::text) OR ((edited_at IS NULL) AND (NOT deleted))))` |
| `request_activity_values_fit_the_kind` | 検査 | `CHECK ( CASE kind WHEN 'ASSIGNEE_CHANGED'::text THEN ((from_value IS NULL) AND (to_value IS NULL) AND (from_user_id IS DISTINCT FROM to_user_id)) WHEN 'COMMENTED'::text THEN ((from_value IS NULL) AND (to_value IS NULL) AND (from_user_id IS NULL) AND (to_user_id IS NULL)) WHEN 'APPROVAL_DECIDED'::text THEN ((from_value IS NULL) AND (to_value = ANY (ARRAY['APPROVED'::text, 'DECLINED'::text])) AND (from_user_id IS NULL) AND (to_user_id IS NULL)) WHEN 'PROBLEM_LINKED'::text THEN ((from_value IS DISTINCT FROM to_value) AND (from_user_id IS NULL) AND (to_user_id IS NULL)) WHEN 'CHANGE_PLANNED'::text THEN ((from_value IS NULL) AND (to_value = ANY (ARRAY['LOW'::text, 'MEDIUM'::text, 'HIGH'::text])) AND (from_user_id IS NULL) AND (to_user_id IS NULL)) WHEN 'LABELS_CHANGED'::text THEN ((from_value IS NOT NULL) AND (to_value IS NOT NULL) AND (from_value <> to_value) AND (from_user_id IS NULL) AND (to_user_id IS NULL)) WHEN 'TEAM_CHANGED'::text THEN ((from_value IS NULL) AND (to_value IS NULL) AND (from_name IS DISTINCT FROM to_name) AND (from_user_id IS NULL) AND (to_user_id IS NULL)) ELSE ((from_value IS NOT NULL) AND (to_value IS NOT NULL) AND (from_user_id IS NULL) AND (to_user_id IS NULL)) END)` |
| `request_activity_actor_id_fkey` | 外部キー | `FOREIGN KEY (actor_id) REFERENCES users(id)` |
| `request_activity_from_user_id_fkey` | 外部キー | `FOREIGN KEY (from_user_id) REFERENCES users(id)` |
| `request_activity_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_activity_to_user_id_fkey` | 外部キー | `FOREIGN KEY (to_user_id) REFERENCES users(id)` |
| `request_activity_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_activity_actor_id_idx` |  |  | `btree (actor_id)` |
| `request_activity_from_user_id_idx` |  |  | `btree (from_user_id)` |
| `request_activity_pkey` | 一意 | 制約 | `btree (id)` |
| `request_activity_request` |  |  | `btree (request_id, created_at, id)` |
| `request_activity_to_user_id_idx` |  |  | `btree (to_user_id)` |

### activity_mentions

論理名: メンション / 主題領域: 依頼 / 作成したマイグレーション: `V44__create_activity_mentions.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `activity_id` | コメント | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 利用者 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `activity_mentions_activity_id_fkey` | 外部キー | `FOREIGN KEY (activity_id) REFERENCES request_activity(id) ON DELETE CASCADE` |
| `activity_mentions_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id)` |
| `activity_mentions_pkey` | 主キー | `PRIMARY KEY (activity_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `activity_mentions_pkey` | 一意 | 制約 | `btree (activity_id, user_id)` |
| `activity_mentions_user_id_idx` |  |  | `btree (user_id)` |

### attachments

論理名: 添付ファイル / 主題領域: 依頼 / 作成したマイグレーション: `V35__create_attachments.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 添付ファイル ID | `uuid` | NOT NULL |  | PK |
| 2 | `uploader_id` | アップロードした人 | `uuid` | NOT NULL |  | FK |
| 3 | `activity_id` | コメント | `uuid` | NULL |  | FK |
| 4 | `file_name` | ファイル名 | `text` | NOT NULL |  |  |
| 5 | `content_type` | 種類 | `text` | NOT NULL |  |  |
| 6 | `size_bytes` | 大きさ | `integer` | NOT NULL |  |  |
| 7 | `content` | 内容 | `bytea` | NOT NULL |  |  |
| 8 | `uploaded_at` | アップロード日時 | `timestamp with time zone` | NOT NULL | `clock_timestamp()` |  |
| 9 | `request_id` | 依頼 | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `attachments_on_a_request_or_a_comment` | 検査 | `CHECK (((request_id IS NULL) OR (activity_id IS NULL)))` |
| `attachments_size_matches_content` | 検査 | `CHECK (((size_bytes > 0) AND (size_bytes = octet_length(content))))` |
| `attachments_activity_id_fkey` | 外部キー | `FOREIGN KEY (activity_id) REFERENCES request_activity(id) ON DELETE CASCADE` |
| `attachments_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `attachments_uploader_id_fkey` | 外部キー | `FOREIGN KEY (uploader_id) REFERENCES users(id)` |
| `attachments_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `attachments_activity_id_idx` |  |  | `btree (activity_id)` |
| `attachments_pkey` | 一意 | 制約 | `btree (id)` |
| `attachments_request_id_idx` |  |  | `btree (request_id)` |
| `attachments_uploader_id_idx` |  |  | `btree (uploader_id)` |

### request_participants

論理名: 依頼の関係者 / 主題領域: 依頼 / 作成したマイグレーション: `V24__create_request_participants.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 関係者 | `uuid` | NOT NULL |  | FK, PK |
| 3 | `added_at` | 追加日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_participants_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_participants_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id)` |
| `request_participants_pkey` | 主キー | `PRIMARY KEY (request_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_participants_pkey` | 一意 | 制約 | `btree (request_id, user_id)` |
| `request_participants_user_id_idx` |  |  | `btree (user_id)` |

### request_labels

論理名: 依頼のラベル / 主題領域: 依頼 / 作成したマイグレーション: `V41__create_request_labels.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `label` | ラベル | `text` | NOT NULL |  | PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_labels_label_check` | 検査 | `CHECK (((label <> ''::text) AND (length(label) <= 50) AND (label !~ '\s'::text)))` |
| `request_labels_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_labels_pkey` | 主キー | `PRIMARY KEY (request_id, label)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_labels_label_idx` |  |  | `btree (label)` |
| `request_labels_pkey` | 一意 | 制約 | `btree (request_id, label)` |

### request_links

論理名: 依頼の関連 / 主題領域: 依頼 / 作成したマイグレーション: `V25__create_request_links.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 関連 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `from_id` | 関連元の依頼 | `uuid` | NOT NULL |  | FK, UQ |
| 3 | `to_id` | 関連先の依頼 | `uuid` | NOT NULL |  | FK, UQ |
| 4 | `kind` | 種類 | `text` | NOT NULL |  |  |
| 5 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_links_kind_is_known` | 検査 | `CHECK ((kind = ANY (ARRAY['RELATES'::text, 'DUPLICATES'::text, 'BLOCKS'::text])))` |
| `request_links_not_to_itself` | 検査 | `CHECK ((from_id <> to_id))` |
| `request_links_from_id_fkey` | 外部キー | `FOREIGN KEY (from_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_links_to_id_fkey` | 外部キー | `FOREIGN KEY (to_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_links_pkey` | 主キー | `PRIMARY KEY (id)` |
| `request_links_once` | 一意 | `UNIQUE (from_id, to_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_links_once` | 一意 | 制約 | `btree (from_id, to_id)` |
| `request_links_pkey` | 一意 | 制約 | `btree (id)` |
| `request_links_to_id_idx` |  |  | `btree (to_id)` |

### staff_field_values

論理名: エージェント用フィールドの値 / 主題領域: 依頼 / 作成したマイグレーション: `V50__create_staff_fields.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `field_id` | フィールド | `uuid` | NOT NULL |  | FK, PK |
| 3 | `value` | 値 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `staff_field_values_field_id_fkey` | 外部キー | `FOREIGN KEY (field_id) REFERENCES staff_fields(id) ON DELETE CASCADE` |
| `staff_field_values_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `staff_field_values_pkey` | 主キー | `PRIMARY KEY (request_id, field_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `staff_field_values_field_id_idx` |  |  | `btree (field_id)` |
| `staff_field_values_pkey` | 一意 | 制約 | `btree (request_id, field_id)` |

### work_logs

論理名: 作業時間 / 主題領域: 依頼 / 作成したマイグレーション: `V45__create_work_logs.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 作業時間 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |
| 3 | `author_id` | 記録した人 | `uuid` | NOT NULL |  | FK |
| 4 | `minutes` | 分 | `integer` | NOT NULL |  |  |
| 5 | `worked_on` | 作業日 | `date` | NOT NULL |  |  |
| 6 | `note` | メモ | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `work_logs_minutes_fit_a_day` | 検査 | `CHECK (((minutes >= 1) AND (minutes <= 1440)))` |
| `work_logs_author_id_fkey` | 外部キー | `FOREIGN KEY (author_id) REFERENCES users(id)` |
| `work_logs_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `work_logs_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `work_logs_author_id_idx` |  |  | `btree (author_id)` |
| `work_logs_pkey` | 一意 | 制約 | `btree (id)` |
| `work_logs_request_id_idx` |  |  | `btree (request_id)` |
| `work_logs_worked_on_idx` |  |  | `btree (worked_on)` |

### request_tasks

論理名: 依頼のタスク / 主題領域: 依頼 / 作成したマイグレーション: `V79__create_request_tasks.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | タスク ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |
| 3 | `title` | タイトル | `text` | NOT NULL |  |  |
| 4 | `team_id` | チーム | `uuid` | NULL |  | FK |
| 5 | `assignee_id` | 担当者 | `uuid` | NULL |  | FK |
| 6 | `status` | 状態 | `text` | NOT NULL |  |  |
| 7 | `created_by` | 作った人 | `uuid` | NULL |  | FK |
| 8 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 9 | `completed_at` | 完了日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_tasks_are_completed_when_done` | 検査 | `CHECK (((status = 'DONE'::text) = (completed_at IS NOT NULL)))` |
| `request_tasks_status_is_known` | 検査 | `CHECK ((status = ANY (ARRAY['TODO'::text, 'IN_PROGRESS'::text, 'DONE'::text])))` |
| `request_tasks_title_is_not_blank` | 検査 | `CHECK ((btrim(title) <> ''::text))` |
| `request_tasks_assignee_id_fkey` | 外部キー | `FOREIGN KEY (assignee_id) REFERENCES users(id)` |
| `request_tasks_created_by_fkey` | 外部キー | `FOREIGN KEY (created_by) REFERENCES users(id)` |
| `request_tasks_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_tasks_team_id_fkey` | 外部キー | `FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE SET NULL (team_id)` |
| `request_tasks_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_tasks_assignee_id_idx` |  |  | `btree (assignee_id)` |
| `request_tasks_created_by_idx` |  |  | `btree (created_by)` |
| `request_tasks_pkey` | 一意 | 制約 | `btree (id)` |
| `request_tasks_request_id_idx` |  |  | `btree (request_id)` |
| `request_tasks_team_id_idx` |  |  | `btree (team_id)` |

### request_assessments

論理名: 依頼の影響度と緊急度 / 主題領域: 依頼 / 作成したマイグレーション: `V83__create_request_assessments.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `impact` | 影響度 | `text` | NOT NULL |  |  |
| 3 | `urgency` | 緊急度 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_assessments_impact_is_known` | 検査 | `CHECK ((impact = ANY (ARRAY['HIGH'::text, 'MEDIUM'::text, 'LOW'::text])))` |
| `request_assessments_urgency_is_known` | 検査 | `CHECK ((urgency = ANY (ARRAY['HIGH'::text, 'MEDIUM'::text, 'LOW'::text])))` |
| `request_assessments_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_assessments_pkey` | 主キー | `PRIMARY KEY (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_assessments_pkey` | 一意 | 制約 | `btree (request_id)` |

### satisfaction_ratings

論理名: 満足度の評価 / 主題領域: 依頼 / 作成したマイグレーション: `V22__create_satisfaction_ratings.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `rating` | 評価 | `smallint` | NOT NULL |  |  |
| 3 | `comment` | コメント | `text` | NOT NULL | `''::text` |  |
| 4 | `rated_at` | 評価日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `satisfaction_ratings_rating_is_in_range` | 検査 | `CHECK (((rating >= 1) AND (rating <= 5)))` |
| `satisfaction_ratings_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `satisfaction_ratings_pkey` | 主キー | `PRIMARY KEY (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `satisfaction_ratings_pkey` | 一意 | 制約 | `btree (request_id)` |

### major_incidents

論理名: 重大インシデント / 主題領域: 依頼 / 作成したマイグレーション: `V55__create_major_incidents.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `declared_by` | 宣言した人 | `uuid` | NOT NULL |  | FK |
| 3 | `declared_at` | 宣言日時 | `timestamp with time zone` | NOT NULL |  |  |
| 4 | `cause` | 原因 | `text` | NULL |  |  |
| 5 | `actions` | 対策 | `text` | NULL |  |  |
| 6 | `reviewed_by` | 振り返った人 | `uuid` | NULL |  | FK |
| 7 | `reviewed_at` | 振り返り日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `major_incidents_review_is_whole` | 検査 | `CHECK ((((cause IS NULL) AND (actions IS NULL) AND (reviewed_at IS NULL) AND (reviewed_by IS NULL)) OR ((cause IS NOT NULL) AND (actions IS NOT NULL) AND (reviewed_at IS NOT NULL) AND (reviewed_by IS NOT NULL))))` |
| `major_incidents_declared_by_fkey` | 外部キー | `FOREIGN KEY (declared_by) REFERENCES users(id)` |
| `major_incidents_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `major_incidents_reviewed_by_fkey` | 外部キー | `FOREIGN KEY (reviewed_by) REFERENCES users(id)` |
| `major_incidents_pkey` | 主キー | `PRIMARY KEY (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `major_incidents_declared_by_idx` |  |  | `btree (declared_by)` |
| `major_incidents_pkey` | 一意 | 制約 | `btree (request_id)` |
| `major_incidents_reviewed_by_idx` |  |  | `btree (reviewed_by)` |

### problem_records

論理名: 問題の記録 / 主題領域: 依頼 / 作成したマイグレーション: `V66__create_problem_records.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `root_cause` | 根本原因 | `text` | NOT NULL |  |  |
| 3 | `workaround` | 回避策 | `text` | NOT NULL |  |  |
| 4 | `known_error` | 既知のエラー | `boolean` | NOT NULL |  |  |
| 5 | `fix_change_id` | 恒久対策の変更 | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `problem_records_known_error_has_workaround` | 検査 | `CHECK (((NOT known_error) OR (workaround <> ''::text)))` |
| `problem_records_fix_change_id_fkey` | 外部キー | `FOREIGN KEY (fix_change_id) REFERENCES service_requests(id) ON DELETE SET NULL (fix_change_id)` |
| `problem_records_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `problem_records_pkey` | 主キー | `PRIMARY KEY (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `problem_records_fix_change_id_idx` |  |  | `btree (fix_change_id)` |
| `problem_records_known_error_idx` |  |  | `btree (request_id) WHERE known_error` |
| `problem_records_pkey` | 一意 | 制約 | `btree (request_id)` |

### change_records

論理名: 変更の記録 / 主題領域: 依頼 / 作成したマイグレーション: `V69__add_change_records.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `emergency` | 緊急 | `boolean` | NOT NULL |  |  |
| 3 | `rollback_plan` | 切り戻し計画 | `text` | NOT NULL |  |  |
| 4 | `result` | 結果 | `text` | NULL |  |  |
| 5 | `review_notes` | 振り返り | `text` | NOT NULL | `''::text` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `change_records_result_is_known` | 検査 | `CHECK ((result = ANY (ARRAY['SUCCESS'::text, 'PARTIAL'::text, 'FAILED'::text])))` |
| `change_records_review_notes_need_a_result` | 検査 | `CHECK (((result IS NOT NULL) OR (review_notes = ''::text)))` |
| `change_records_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `change_records_pkey` | 主キー | `PRIMARY KEY (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `change_records_pkey` | 一意 | 制約 | `btree (request_id)` |

## チーム

### teams

論理名: チーム / 主題領域: チーム / 作成したマイグレーション: `V47__create_teams.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | チーム ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, UQ |
| 3 | `name` | 名前 | `text` | NOT NULL |  | UQ |
| 4 | `assignment` | 割り当て方 | `text` | NOT NULL | `'MANUAL'::text` |  |
| 5 | `last_assigned_id` | 最後に割り当てた人 | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `teams_assignment_is_known` | 検査 | `CHECK ((assignment = ANY (ARRAY['MANUAL'::text, 'ROUND_ROBIN'::text, 'FEWEST_OPEN'::text])))` |
| `teams_last_assigned_id_fkey` | 外部キー | `FOREIGN KEY (last_assigned_id) REFERENCES users(id) ON DELETE SET NULL (last_assigned_id)` |
| `teams_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `teams_pkey` | 主キー | `PRIMARY KEY (id)` |
| `teams_project_id_name_key` | 一意 | `UNIQUE (project_id, name)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `teams_last_assigned_id_idx` |  |  | `btree (last_assigned_id)` |
| `teams_pkey` | 一意 | 制約 | `btree (id)` |
| `teams_project_id_name_key` | 一意 | 制約 | `btree (project_id, name)` |

### team_members

論理名: チームのメンバー / 主題領域: チーム / 作成したマイグレーション: `V47__create_teams.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `team_id` | チーム | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | メンバー | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `team_members_team_id_fkey` | 外部キー | `FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE` |
| `team_members_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `team_members_pkey` | 主キー | `PRIMARY KEY (team_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `team_members_pkey` | 一意 | 制約 | `btree (team_id, user_id)` |
| `team_members_user_id_idx` |  |  | `btree (user_id)` |

### request_type_teams

論理名: 依頼タイプの担当チーム / 主題領域: チーム / 作成したマイグレーション: `V49__create_request_type_teams.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_type_id` | 依頼タイプ | `uuid` | NOT NULL |  | FK, PK |
| 2 | `team_id` | チーム | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_type_teams_request_type_id_fkey` | 外部キー | `FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE` |
| `request_type_teams_team_id_fkey` | 外部キー | `FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE` |
| `request_type_teams_pkey` | 主キー | `PRIMARY KEY (request_type_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_type_teams_pkey` | 一意 | 制約 | `btree (request_type_id)` |
| `request_type_teams_team_id_idx` |  |  | `btree (team_id)` |

## 営業時間と SLA

### project_calendars

論理名: 営業カレンダー / 主題領域: 営業時間と SLA / 作成したマイグレーション: `V7__create_business_calendars.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `time_zone` | タイムゾーン | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `project_calendars_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `project_calendars_pkey` | 主キー | `PRIMARY KEY (project_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `project_calendars_pkey` | 一意 | 制約 | `btree (project_id)` |

### project_working_hours

論理名: 営業時間 / 主題領域: 営業時間と SLA / 作成したマイグレーション: `V7__create_business_calendars.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `day_of_week` | 曜日 | `text` | NOT NULL |  | PK |
| 3 | `start_time` | 開始時刻 | `time without time zone` | NOT NULL |  |  |
| 4 | `end_time` | 終了時刻 | `time without time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `project_working_hours_day_of_week_is_known` | 検査 | `CHECK ((day_of_week = ANY (ARRAY['MONDAY'::text, 'TUESDAY'::text, 'WEDNESDAY'::text, 'THURSDAY'::text, 'FRIDAY'::text, 'SATURDAY'::text, 'SUNDAY'::text])))` |
| `project_working_hours_start_before_end` | 検査 | `CHECK ((start_time < end_time))` |
| `project_working_hours_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES project_calendars(project_id) ON DELETE CASCADE` |
| `project_working_hours_pkey` | 主キー | `PRIMARY KEY (project_id, day_of_week)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `project_working_hours_pkey` | 一意 | 制約 | `btree (project_id, day_of_week)` |

### project_holidays

論理名: 祝日 / 主題領域: 営業時間と SLA / 作成したマイグレーション: `V7__create_business_calendars.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `date` | 日付 | `date` | NOT NULL |  | PK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `project_holidays_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES project_calendars(project_id) ON DELETE CASCADE` |
| `project_holidays_pkey` | 主キー | `PRIMARY KEY (project_id, date)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `project_holidays_pkey` | 一意 | 制約 | `btree (project_id, date)` |

### project_sla_goals

論理名: プロジェクトの SLA 目標 / 主題領域: 営業時間と SLA / 作成したマイグレーション: `V8__create_sla_goals.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `metric` | 指標 | `text` | NOT NULL |  | PK |
| 3 | `priority` | 優先度 | `text` | NOT NULL |  | PK |
| 4 | `target_minutes` | 目標の分 | `integer` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `project_sla_goals_metric_is_known` | 検査 | `CHECK ((metric = ANY (ARRAY['FIRST_RESPONSE'::text, 'RESOLUTION'::text])))` |
| `project_sla_goals_priority_is_known` | 検査 | `CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text])))` |
| `project_sla_goals_target_fits` | 検査 | `CHECK (((target_minutes >= 1) AND (target_minutes <= 60000)))` |
| `project_sla_goals_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `project_sla_goals_pkey` | 主キー | `PRIMARY KEY (project_id, metric, priority)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `project_sla_goals_pkey` | 一意 | 制約 | `btree (project_id, metric, priority)` |

### request_type_sla_goals

論理名: 依頼タイプの SLA 目標 / 主題領域: 営業時間と SLA / 作成したマイグレーション: `V60__create_request_type_sla_goals.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_type_id` | 依頼タイプ | `uuid` | NOT NULL |  | FK, PK |
| 2 | `metric` | 指標 | `text` | NOT NULL |  | PK |
| 3 | `priority` | 優先度 | `text` | NOT NULL |  | PK |
| 4 | `target_minutes` | 目標の分 | `integer` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_type_sla_goals_metric_is_known` | 検査 | `CHECK ((metric = ANY (ARRAY['FIRST_RESPONSE'::text, 'RESOLUTION'::text])))` |
| `request_type_sla_goals_priority_is_known` | 検査 | `CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text])))` |
| `request_type_sla_goals_target_fits` | 検査 | `CHECK (((target_minutes >= 1) AND (target_minutes <= 60000)))` |
| `request_type_sla_goals_request_type_id_fkey` | 外部キー | `FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE` |
| `request_type_sla_goals_pkey` | 主キー | `PRIMARY KEY (request_type_id, metric, priority)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_type_sla_goals_pkey` | 一意 | 制約 | `btree (request_type_id, metric, priority)` |

### sla_metrics

論理名: SLA の指標 / 主題領域: 営業時間と SLA / 作成したマイグレーション: `V61__create_sla_metrics.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 指標 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, UQ |
| 3 | `name` | 名前 | `text` | NOT NULL |  | UQ |
| 4 | `starts_on` | 開始の条件 | `text` | NOT NULL |  |  |
| 5 | `stops_on` | 停止の条件 | `text` | NOT NULL |  |  |
| 6 | `paused_in` | 一時停止するステータス分類 | `text[]` | NOT NULL | `'{}'::text[]` |  |
| 7 | `position` | 表示順 | `integer` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `sla_metrics_paused_in_is_known` | 検査 | `CHECK ((paused_in <@ ARRAY['WAITING_FOR_SUPPORT'::text, 'IN_PROGRESS'::text, 'WAITING_FOR_CUSTOMER'::text, 'RESOLVED'::text, 'CLOSED'::text]))` |
| `sla_metrics_starts_on_is_known` | 検査 | `CHECK ((starts_on = ANY (ARRAY['REQUEST_CREATED'::text, 'WORK_STARTED'::text])))` |
| `sla_metrics_stops_on_is_known` | 検査 | `CHECK ((stops_on = ANY (ARRAY['FIRST_REPLY'::text, 'WORK_STARTED'::text, 'RESOLVED'::text])))` |
| `sla_metrics_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `sla_metrics_pkey` | 主キー | `PRIMARY KEY (id)` |
| `sla_metrics_project_id_name_key` | 一意 | `UNIQUE (project_id, name)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `sla_metrics_pkey` | 一意 | 制約 | `btree (id)` |
| `sla_metrics_project_id_name_key` | 一意 | 制約 | `btree (project_id, name)` |

### sla_metric_goals

論理名: SLA の指標の目標 / 主題領域: 営業時間と SLA / 作成したマイグレーション: `V61__create_sla_metrics.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `metric_id` | 指標 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `priority` | 優先度 | `text` | NOT NULL |  | PK |
| 3 | `target_minutes` | 目標の分 | `integer` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `sla_metric_goals_priority_is_known` | 検査 | `CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text])))` |
| `sla_metric_goals_target_fits` | 検査 | `CHECK (((target_minutes >= 1) AND (target_minutes <= 60000)))` |
| `sla_metric_goals_metric_id_fkey` | 外部キー | `FOREIGN KEY (metric_id) REFERENCES sla_metrics(id) ON DELETE CASCADE` |
| `sla_metric_goals_pkey` | 主キー | `PRIMARY KEY (metric_id, priority)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `sla_metric_goals_pkey` | 一意 | 制約 | `btree (metric_id, priority)` |

## 受付チャネル

### project_email_channels

論理名: メールの受付窓口 / 主題領域: 受付チャネル / 作成したマイグレーション: `V9__create_email_channels.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `address` | アドレス | `text` | NOT NULL |  |  |
| 3 | `request_type_id` | 依頼タイプ | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `project_email_channels_address_is_lowercase` | 検査 | `CHECK ((address = lower(address)))` |
| `project_email_channels_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `project_email_channels_request_type_in_same_project` | 外部キー | `FOREIGN KEY (request_type_id, project_id) REFERENCES request_types(id, project_id)` |
| `project_email_channels_pkey` | 主キー | `PRIMARY KEY (project_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `project_email_channels_address_key` | 一意 |  | `btree (address)` |
| `project_email_channels_pkey` | 一意 | 制約 | `btree (project_id)` |
| `project_email_channels_request_type_in_same_project_idx` |  |  | `btree (request_type_id, project_id)` |

### received_mails

論理名: 受信済みのメール / 主題領域: 受付チャネル / 作成したマイグレーション: `V9__create_email_channels.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `message_id` | Message-ID | `text` | NOT NULL |  | PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `received_mails_pkey` | 主キー | `PRIMARY KEY (message_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `received_mails_pkey` | 一意 | 制約 | `btree (message_id)` |

### request_webhooks

論理名: 依頼の Webhook / 主題領域: 受付チャネル / 作成したマイグレーション: `V34__create_request_webhooks.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | Webhook ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK |
| 3 | `request_type_id` | 依頼タイプ | `uuid` | NOT NULL |  | FK |
| 4 | `name` | 名前 | `text` | NOT NULL |  |  |
| 5 | `token_hash` | トークンのハッシュ | `text` | NOT NULL |  | UQ |
| 6 | `reporter_id` | 報告者 | `uuid` | NOT NULL |  | FK |
| 7 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 8 | `last_received_at` | 最後に受け付けた日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_webhooks_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `request_webhooks_reporter_id_fkey` | 外部キー | `FOREIGN KEY (reporter_id) REFERENCES users(id)` |
| `request_webhooks_request_type_in_same_project` | 外部キー | `FOREIGN KEY (request_type_id, project_id) REFERENCES request_types(id, project_id)` |
| `request_webhooks_pkey` | 主キー | `PRIMARY KEY (id)` |
| `request_webhooks_token_hash_key` | 一意 | `UNIQUE (token_hash)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_webhooks_pkey` | 一意 | 制約 | `btree (id)` |
| `request_webhooks_project_id_idx` |  |  | `btree (project_id)` |
| `request_webhooks_reporter_id_idx` |  |  | `btree (reporter_id)` |
| `request_webhooks_request_type_in_same_project_idx` |  |  | `btree (request_type_id, project_id)` |
| `request_webhooks_token_hash_key` | 一意 | 制約 | `btree (token_hash)` |

### webhook_alerts

論理名: Webhook のアラート / 主題領域: 受付チャネル / 作成したマイグレーション: `V34__create_request_webhooks.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `webhook_id` | Webhook | `uuid` | NOT NULL |  | FK, PK |
| 2 | `alert_key` | アラートのキー | `text` | NOT NULL |  | PK |
| 3 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `webhook_alerts_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `webhook_alerts_webhook_id_fkey` | 外部キー | `FOREIGN KEY (webhook_id) REFERENCES request_webhooks(id) ON DELETE CASCADE` |
| `webhook_alerts_pkey` | 主キー | `PRIMARY KEY (webhook_id, alert_key)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `webhook_alerts_pkey` | 一意 | 制約 | `btree (webhook_id, alert_key)` |
| `webhook_alerts_request_id_idx` |  |  | `btree (request_id)` |

## お客様への連絡と定型文

### customer_notice_templates

論理名: お客様への通知のひな形 / 主題領域: お客様への連絡と定型文 / 作成したマイグレーション: `V26__create_customer_notice_templates.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `event` | 出来事 | `text` | NOT NULL |  | PK |
| 3 | `enabled` | 送る | `boolean` | NOT NULL |  |  |
| 4 | `subject` | 件名 | `text` | NOT NULL |  |  |
| 5 | `body` | 本文 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `customer_notice_templates_event_is_known` | 検査 | `CHECK ((event = ANY (ARRAY['SUBMITTED'::text, 'REPLIED'::text, 'STATUS_CHANGED'::text])))` |
| `customer_notice_templates_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `customer_notice_templates_pkey` | 主キー | `PRIMARY KEY (project_id, event)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `customer_notice_templates_pkey` | 一意 | 制約 | `btree (project_id, event)` |

### reply_templates

論理名: 返信の定型文 / 主題領域: お客様への連絡と定型文 / 作成したマイグレーション: `V43__create_reply_templates.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 定型文 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, UQ |
| 3 | `name` | 名前 | `text` | NOT NULL |  | UQ |
| 4 | `body` | 本文 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `reply_templates_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `reply_templates_pkey` | 主キー | `PRIMARY KEY (id)` |
| `reply_templates_project_id_name_key` | 一意 | `UNIQUE (project_id, name)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `reply_templates_pkey` | 一意 | 制約 | `btree (id)` |
| `reply_templates_project_id_name_key` | 一意 | 制約 | `btree (project_id, name)` |

## 自動化

### automation_rules

論理名: 自動化のルール / 主題領域: 自動化 / 作成したマイグレーション: `V16__create_automation_rules.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | ルール ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `enabled` | 有効 | `boolean` | NOT NULL |  |  |
| 5 | `fires_on` | きっかけ | `text` | NOT NULL |  |  |
| 6 | `conditions` | 条件 | `jsonb` | NOT NULL |  |  |
| 7 | `actions` | 操作 | `jsonb` | NOT NULL |  |  |
| 8 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 9 | `wait_minutes` | 待つ分 | `integer` | NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `automation_rules_fires_on_is_known` | 検査 | `CHECK ((fires_on = ANY (ARRAY['REQUEST_CREATED'::text, 'STATUS_CHANGED'::text, 'CUSTOMER_REPLIED'::text, 'COMMENT_ADDED'::text, 'PRIORITY_CHANGED'::text, 'ASSIGNEE_CHANGED'::text, 'REQUEST_IDLE'::text, 'SLA_NEARLY_BREACHED'::text])))` |
| `automation_rules_timed_triggers_wait` | 検査 | `CHECK (((fires_on = ANY (ARRAY['REQUEST_IDLE'::text, 'SLA_NEARLY_BREACHED'::text])) = (wait_minutes IS NOT NULL)))` |
| `automation_rules_wait_is_positive` | 検査 | `CHECK ((wait_minutes > 0))` |
| `automation_rules_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `automation_rules_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `automation_rules_pkey` | 一意 | 制約 | `btree (id)` |
| `automation_rules_project` |  |  | `btree (project_id, created_at)` |

### automation_runs

論理名: 自動化の実行記録 / 主題領域: 自動化 / 作成したマイグレーション: `V16__create_automation_rules.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 実行 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `rule_id` | ルール | `uuid` | NOT NULL |  | FK |
| 3 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |
| 4 | `outcome` | 結果 | `text` | NOT NULL |  |  |
| 5 | `detail` | 詳細 | `text` | NOT NULL |  |  |
| 6 | `created_at` | 実行日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `automation_runs_outcome_is_known` | 検査 | `CHECK ((outcome = ANY (ARRAY['SUCCEEDED'::text, 'FAILED'::text])))` |
| `automation_runs_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `automation_runs_rule_id_fkey` | 外部キー | `FOREIGN KEY (rule_id) REFERENCES automation_rules(id) ON DELETE CASCADE` |
| `automation_runs_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `automation_runs_pkey` | 一意 | 制約 | `btree (id)` |
| `automation_runs_request_id_idx` |  |  | `btree (request_id)` |
| `automation_runs_rule` |  |  | `btree (rule_id, created_at DESC)` |
| `automation_runs_rule_request` |  |  | `btree (rule_id, request_id, created_at)` |

## ナレッジベース

### articles

論理名: 記事 / 主題領域: ナレッジベース / 作成したマイグレーション: `V14__create_articles.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 記事 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK |
| 3 | `title` | 題名 | `text` | NOT NULL |  |  |
| 4 | `body` | 本文 | `text` | NOT NULL |  |  |
| 5 | `published` | 公開 | `boolean` | NOT NULL | `false` |  |
| 6 | `updated_at` | 更新日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `articles_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `articles_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `articles_pkey` | 一意 | 制約 | `btree (id)` |
| `articles_project` |  |  | `btree (project_id, updated_at DESC)` |

### request_articles

論理名: 依頼から作った記事 / 主題領域: ナレッジベース / 作成したマイグレーション: `V85__create_request_articles.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `article_id` | 記事 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_articles_article_id_fkey` | 外部キー | `FOREIGN KEY (article_id) REFERENCES articles(id) ON DELETE CASCADE` |
| `request_articles_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_articles_pkey` | 主キー | `PRIMARY KEY (article_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_articles_pkey` | 一意 | 制約 | `btree (article_id)` |
| `request_articles_request_id_idx` |  |  | `btree (request_id)` |

### article_feedback

論理名: 記事の評価 / 主題領域: ナレッジベース / 作成したマイグレーション: `V15__create_article_feedback.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `article_id` | 記事 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 利用者 | `uuid` | NOT NULL |  | FK, PK |
| 3 | `helpful` | 役に立った | `boolean` | NOT NULL |  |  |
| 4 | `updated_at` | 更新日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `article_feedback_article_id_fkey` | 外部キー | `FOREIGN KEY (article_id) REFERENCES articles(id) ON DELETE CASCADE` |
| `article_feedback_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `article_feedback_pkey` | 主キー | `PRIMARY KEY (article_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `article_feedback_pkey` | 一意 | 制約 | `btree (article_id, user_id)` |
| `article_feedback_user_id_idx` |  |  | `btree (user_id)` |

### article_thumbnails

論理名: 記事のサムネイル / 主題領域: ナレッジベース / 作成したマイグレーション: `V21__create_article_thumbnails.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `article_id` | 記事 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `image` | 画像 | `bytea` | NOT NULL |  |  |
| 3 | `updated_at` | 更新日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `article_thumbnails_article_id_fkey` | 外部キー | `FOREIGN KEY (article_id) REFERENCES articles(id) ON DELETE CASCADE` |
| `article_thumbnails_pkey` | 主キー | `PRIMARY KEY (article_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `article_thumbnails_pkey` | 一意 | 制約 | `btree (article_id)` |

## 資産とサービス

### asset_types

論理名: 資産の種類 / 主題領域: 資産とサービス / 作成したマイグレーション: `V20__create_assets.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 種類 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `name` | 名前 | `text` | NOT NULL |  |  |
| 3 | `attributes` | 属性名 | `text[]` | NOT NULL | `'{}'::text[]` |  |
| 4 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `asset_types_attributes_are_few` | 検査 | `CHECK ((cardinality(attributes) <= 20))` |
| `asset_types_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `asset_types_name_key` | 一意 |  | `btree (lower(name))` |
| `asset_types_pkey` | 一意 | 制約 | `btree (id)` |

### assets

論理名: 資産 / 主題領域: 資産とサービス / 作成したマイグレーション: `V20__create_assets.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 資産 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `type_id` | 種類 | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `owner_id` | 持ち主 | `uuid` | NULL |  | FK |
| 5 | `attributes` | 属性 | `jsonb` | NOT NULL | `'[]'::jsonb` |  |
| 6 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 7 | `updated_at` | 更新日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `assets_attributes_is_array` | 検査 | `CHECK ((jsonb_typeof(attributes) = 'array'::text))` |
| `assets_owner_id_fkey` | 外部キー | `FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE SET NULL (owner_id)` |
| `assets_type_id_fkey` | 外部キー | `FOREIGN KEY (type_id) REFERENCES asset_types(id)` |
| `assets_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `assets_owner_id_idx` |  |  | `btree (owner_id)` |
| `assets_pkey` | 一意 | 制約 | `btree (id)` |
| `assets_type_name_key` | 一意 |  | `btree (type_id, lower(name))` |

### asset_relations

論理名: 資産の関係 / 主題領域: 資産とサービス / 作成したマイグレーション: `V81__create_asset_relations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 関係 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `from_id` | 依存元の資産 | `uuid` | NOT NULL |  | FK, UQ |
| 3 | `to_id` | 依存先の資産 | `uuid` | NOT NULL |  | FK, UQ |
| 4 | `kind` | 種類 | `text` | NOT NULL |  |  |
| 5 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `asset_relations_join_two_assets` | 検査 | `CHECK ((from_id <> to_id))` |
| `asset_relations_kind_is_known` | 検査 | `CHECK ((kind = ANY (ARRAY['DEPENDS_ON'::text, 'RUNS_ON'::text, 'PART_OF'::text])))` |
| `asset_relations_from_id_fkey` | 外部キー | `FOREIGN KEY (from_id) REFERENCES assets(id) ON DELETE CASCADE` |
| `asset_relations_to_id_fkey` | 外部キー | `FOREIGN KEY (to_id) REFERENCES assets(id) ON DELETE CASCADE` |
| `asset_relations_pkey` | 主キー | `PRIMARY KEY (id)` |
| `asset_relations_once` | 一意 | `UNIQUE (from_id, to_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `asset_relations_once` | 一意 | 制約 | `btree (from_id, to_id)` |
| `asset_relations_pkey` | 一意 | 制約 | `btree (id)` |
| `asset_relations_to_id_idx` |  |  | `btree (to_id)` |

### request_assets

論理名: 依頼の資産 / 主題領域: 資産とサービス / 作成したマイグレーション: `V20__create_assets.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `asset_id` | 資産 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_assets_asset_id_fkey` | 外部キー | `FOREIGN KEY (asset_id) REFERENCES assets(id) ON DELETE CASCADE` |
| `request_assets_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_assets_pkey` | 主キー | `PRIMARY KEY (request_id, asset_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_assets_asset_id_idx` |  |  | `btree (asset_id)` |
| `request_assets_pkey` | 一意 | 制約 | `btree (request_id, asset_id)` |

### services

論理名: サービス / 主題領域: 資産とサービス / 作成したマイグレーション: `V53__create_services.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | サービス ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `name` | 名前 | `text` | NOT NULL |  |  |
| 3 | `description` | 説明 | `text` | NOT NULL |  |  |
| 4 | `tier` | 重要度 | `text` | NOT NULL |  |  |
| 5 | `owner_id` | 責任者 | `uuid` | NULL |  | FK |
| 6 | `help_desk_id` | 受け付けるヘルプデスク | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `services_tier_is_known` | 検査 | `CHECK ((tier = ANY (ARRAY['TIER_1'::text, 'TIER_2'::text, 'TIER_3'::text, 'TIER_4'::text])))` |
| `services_help_desk_id_fkey` | 外部キー | `FOREIGN KEY (help_desk_id) REFERENCES service_projects(id) ON DELETE SET NULL` |
| `services_owner_id_fkey` | 外部キー | `FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE SET NULL (owner_id)` |
| `services_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `services_help_desk` |  |  | `btree (help_desk_id)` |
| `services_name_key` | 一意 |  | `btree (lower(name))` |
| `services_owner_id_idx` |  |  | `btree (owner_id)` |
| `services_pkey` | 一意 | 制約 | `btree (id)` |

### contracts

論理名: 契約 / 主題領域: 資産とサービス / 作成したマイグレーション: `V89__add_contracts.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 契約 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
| 3 | `company_id` | 顧客企業 | `uuid` | NULL |  | FK |
| 4 | `organization_id` | 組織 | `uuid` | NULL |  | FK |
| 5 | `starts_on` | 開始日 | `date` | NOT NULL |  |  |
| 6 | `ends_on` | 終了日 | `date` | NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `contracts_party_is_one` | 検査 | `CHECK ((num_nonnulls(company_id, organization_id) = 1))` |
| `contracts_period_is_ordered` | 検査 | `CHECK (((ends_on IS NULL) OR (ends_on >= starts_on)))` |
| `contracts_company_id_fkey` | 外部キー | `FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE` |
| `contracts_organization_id_fkey` | 外部キー | `FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE` |
| `contracts_service_id_fkey` | 外部キー | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `contracts_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `contracts_company` |  |  | `btree (company_id)` |
| `contracts_organization` |  |  | `btree (organization_id)` |
| `contracts_pkey` | 一意 | 制約 | `btree (id)` |
| `contracts_service` |  |  | `btree (service_id)` |

### service_assets

論理名: サービスを支える資産 / 主題領域: 資産とサービス / 作成したマイグレーション: `V82__create_service_assets.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `service_id` | サービス | `uuid` | NOT NULL |  | FK, PK |
| 2 | `asset_id` | 資産 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `service_assets_asset_id_fkey` | 外部キー | `FOREIGN KEY (asset_id) REFERENCES assets(id) ON DELETE CASCADE` |
| `service_assets_service_id_fkey` | 外部キー | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `service_assets_pkey` | 主キー | `PRIMARY KEY (service_id, asset_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `service_assets_asset_id_idx` |  |  | `btree (asset_id)` |
| `service_assets_pkey` | 一意 | 制約 | `btree (service_id, asset_id)` |

### request_services

論理名: 依頼の影響するサービス / 主題領域: 資産とサービス / 作成したマイグレーション: `V54__create_request_services.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `request_services_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_services_service_id_fkey` | 外部キー | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `request_services_pkey` | 主キー | `PRIMARY KEY (request_id, service_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_services_pkey` | 一意 | 制約 | `btree (request_id, service_id)` |
| `request_services_service_id_idx` |  |  | `btree (service_id)` |

## アラートとオンコール

### alert_integrations

論理名: アラートの連携 / 主題領域: アラートとオンコール / 作成したマイグレーション: `V38__create_alerts.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 連携 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `token_hash` | トークンのハッシュ | `text` | NOT NULL |  | UQ |
| 5 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 6 | `last_received_at` | 最後に受け付けた日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `alert_integrations_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `alert_integrations_pkey` | 主キー | `PRIMARY KEY (id)` |
| `alert_integrations_token_hash_key` | 一意 | `UNIQUE (token_hash)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `alert_integrations_pkey` | 一意 | 制約 | `btree (id)` |
| `alert_integrations_project_id_idx` |  |  | `btree (project_id)` |
| `alert_integrations_token_hash_key` | 一意 | 制約 | `btree (token_hash)` |

### alerts

論理名: アラート / 主題領域: アラートとオンコール / 作成したマイグレーション: `V38__create_alerts.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | アラート ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK |
| 3 | `integration_id` | 連携 | `uuid` | NULL |  | FK |
| 4 | `alias` | 別名 | `text` | NULL |  |  |
| 5 | `message` | メッセージ | `text` | NOT NULL |  |  |
| 6 | `description` | 説明 | `text` | NOT NULL | `''::text` |  |
| 7 | `priority` | 優先度 | `text` | NOT NULL |  |  |
| 8 | `status` | 状態 | `text` | NOT NULL | `'OPEN'::text` |  |
| 9 | `occurrences` | 発生回数 | `integer` | NOT NULL | `1` |  |
| 10 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 11 | `last_occurred_at` | 最後の発生日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 12 | `responder_id` | 対応者 | `uuid` | NULL |  | FK |
| 13 | `acknowledged_by` | 確認した人 | `uuid` | NULL |  | FK |
| 14 | `acknowledged_at` | 確認日時 | `timestamp with time zone` | NULL |  |  |
| 15 | `closed_by` | 閉じた人 | `uuid` | NULL |  | FK |
| 16 | `closed_at` | 閉じた日時 | `timestamp with time zone` | NULL |  |  |
| 17 | `request_id` | 依頼 | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `alerts_check` | 検査 | `CHECK (((status = 'CLOSED'::text) = (closed_at IS NOT NULL)))` |
| `alerts_check1` | 検査 | `CHECK (((acknowledged_at IS NULL) = (acknowledged_by IS NULL)))` |
| `alerts_occurrences_check` | 検査 | `CHECK ((occurrences >= 1))` |
| `alerts_priority_is_known` | 検査 | `CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text])))` |
| `alerts_status_is_known` | 検査 | `CHECK ((status = ANY (ARRAY['OPEN'::text, 'ACKNOWLEDGED'::text, 'CLOSED'::text])))` |
| `alerts_acknowledged_by_fkey` | 外部キー | `FOREIGN KEY (acknowledged_by) REFERENCES users(id)` |
| `alerts_closed_by_fkey` | 外部キー | `FOREIGN KEY (closed_by) REFERENCES users(id)` |
| `alerts_integration_id_fkey` | 外部キー | `FOREIGN KEY (integration_id) REFERENCES alert_integrations(id) ON DELETE SET NULL (integration_id)` |
| `alerts_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `alerts_request_id_fkey` | 外部キー | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE SET NULL (request_id)` |
| `alerts_responder_id_fkey` | 外部キー | `FOREIGN KEY (responder_id) REFERENCES users(id)` |
| `alerts_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `alerts_acknowledged_by_idx` |  |  | `btree (acknowledged_by)` |
| `alerts_closed_by_idx` |  |  | `btree (closed_by)` |
| `alerts_open_alias_idx` | 一意 |  | `btree (integration_id, alias) WHERE (status <> 'CLOSED'::text)` |
| `alerts_pkey` | 一意 | 制約 | `btree (id)` |
| `alerts_project_id_status_idx` |  |  | `btree (project_id, status)` |
| `alerts_request_id_idx` |  |  | `btree (request_id)` |
| `alerts_responder_id_idx` |  |  | `btree (responder_id)` |

### escalation_steps

論理名: エスカレーションの手順 / 主題領域: アラートとオンコール / 作成したマイグレーション: `V39__create_escalation_steps.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `position` | 順番 | `integer` | NOT NULL |  | PK |
| 3 | `after_minutes` | 経過分 | `integer` | NOT NULL |  |  |
| 4 | `target` | 知らせる相手 | `text` | NOT NULL |  |  |
| 5 | `user_id` | 利用者 | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `escalation_steps_after_minutes_check` | 検査 | `CHECK (((after_minutes >= 1) AND (after_minutes <= 1440)))` |
| `escalation_steps_check` | 検査 | `CHECK (((target = 'USER'::text) = (user_id IS NOT NULL)))` |
| `escalation_steps_position_check` | 検査 | `CHECK (("position" >= 0))` |
| `escalation_steps_target_is_known` | 検査 | `CHECK ((target = ANY (ARRAY['NEXT_ON_CALL'::text, 'ADMINS'::text, 'USER'::text])))` |
| `escalation_steps_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `escalation_steps_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id)` |
| `escalation_steps_pkey` | 主キー | `PRIMARY KEY (project_id, "position")` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `escalation_steps_pkey` | 一意 | 制約 | `btree (project_id, "position")` |
| `escalation_steps_user_id_idx` |  |  | `btree (user_id)` |

### alert_escalations

論理名: アラートのエスカレーション / 主題領域: アラートとオンコール / 作成したマイグレーション: `V39__create_escalation_steps.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `alert_id` | アラート | `uuid` | NOT NULL |  | FK, PK |
| 2 | `position` | 手順の順番 | `integer` | NOT NULL |  | PK |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `alert_escalations_position_check` | 検査 | `CHECK (("position" >= 0))` |
| `alert_escalations_alert_id_fkey` | 外部キー | `FOREIGN KEY (alert_id) REFERENCES alerts(id) ON DELETE CASCADE` |
| `alert_escalations_pkey` | 主キー | `PRIMARY KEY (alert_id, "position")` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `alert_escalations_pkey` | 一意 | 制約 | `btree (alert_id, "position")` |

### on_call_rotations

論理名: オンコールのローテーション / 主題領域: アラートとオンコール / 作成したマイグレーション: `V37__create_on_call_rotations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `first_handoff` | 最初の交代日時 | `timestamp without time zone` | NOT NULL |  |  |
| 3 | `shift_days` | 交代の日数 | `integer` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `on_call_rotations_shift_days_check` | 検査 | `CHECK (((shift_days >= 1) AND (shift_days <= 28)))` |
| `on_call_rotations_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `on_call_rotations_pkey` | 主キー | `PRIMARY KEY (project_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `on_call_rotations_pkey` | 一意 | 制約 | `btree (project_id)` |

### on_call_members

論理名: オンコールのメンバー / 主題領域: アラートとオンコール / 作成したマイグレーション: `V37__create_on_call_rotations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK, UQ |
| 2 | `position` | 順番 | `integer` | NOT NULL |  | PK |
| 3 | `user_id` | メンバー | `uuid` | NOT NULL |  | FK, UQ |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `on_call_members_position_check` | 検査 | `CHECK (("position" >= 0))` |
| `on_call_members_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES on_call_rotations(project_id) ON DELETE CASCADE` |
| `on_call_members_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id)` |
| `on_call_members_pkey` | 主キー | `PRIMARY KEY (project_id, "position")` |
| `on_call_members_project_id_user_id_key` | 一意 | `UNIQUE (project_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `on_call_members_pkey` | 一意 | 制約 | `btree (project_id, "position")` |
| `on_call_members_project_id_user_id_key` | 一意 | 制約 | `btree (project_id, user_id)` |
| `on_call_members_user_id_idx` |  |  | `btree (user_id)` |

### on_call_overrides

論理名: オンコールの代わり / 主題領域: アラートとオンコール / 作成したマイグレーション: `V37__create_on_call_rotations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 代わり ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK |
| 3 | `user_id` | 代わりの当番 | `uuid` | NOT NULL |  | FK |
| 4 | `starts_at` | 開始日時 | `timestamp with time zone` | NOT NULL |  |  |
| 5 | `ends_at` | 終了日時 | `timestamp with time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `on_call_overrides_check` | 検査 | `CHECK ((ends_at > starts_at))` |
| `on_call_overrides_project_id_fkey` | 外部キー | `FOREIGN KEY (project_id) REFERENCES on_call_rotations(project_id) ON DELETE CASCADE` |
| `on_call_overrides_user_id_fkey` | 外部キー | `FOREIGN KEY (user_id) REFERENCES users(id)` |
| `on_call_overrides_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `on_call_overrides_pkey` | 一意 | 制約 | `btree (id)` |
| `on_call_overrides_project_id_idx` |  |  | `btree (project_id)` |
| `on_call_overrides_user_id_idx` |  |  | `btree (user_id)` |

## キューの保存フィルター

### saved_queue_filters

論理名: 保存フィルター / 主題領域: キューの保存フィルター / 作成したマイグレーション: `V10__create_saved_queue_filters.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | フィルター ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `owner_id` | 持ち主 | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `shared` | 共有 | `boolean` | NOT NULL |  |  |
| 5 | `project_keys` | プロジェクトのキー | `text[]` | NOT NULL |  |  |
| 6 | `request_type_ids` | 依頼タイプ | `uuid[]` | NOT NULL |  |  |
| 7 | `statuses` | ステータス分類 | `text[]` | NOT NULL |  |  |
| 8 | `priorities` | 優先度 | `text[]` | NOT NULL |  |  |
| 9 | `assignee_me` | 自分が担当 | `boolean` | NOT NULL |  |  |
| 10 | `assignee_unassigned` | 未割り当て | `boolean` | NOT NULL |  |  |
| 11 | `assignee_ids` | 担当者 | `uuid[]` | NOT NULL |  |  |
| 12 | `sla` | SLA | `text` | NOT NULL |  |  |
| 13 | `work_categories` | 作業の分類 | `text[]` | NOT NULL | `'{}'::text[]` |  |
| 14 | `search_text` | 検索文字列 | `text` | NOT NULL | `''::text` |  |
| 15 | `labels` | ラベル | `text[]` | NOT NULL | `'{}'::text[]` |  |
| 16 | `reporter_text` | 報告者の文字列 | `text` | NOT NULL | `''::text` |  |
| 17 | `created_within_days` | 作成からの日数 | `integer` | NULL |  |  |
| 18 | `not_updated_for_days` | 更新のない日数 | `integer` | NULL |  |  |
| 19 | `queue_order` | 並び順 | `text` | NOT NULL | `'RECENTLY_UPDATED'::text` |  |
| 20 | `team_ids` | チーム | `uuid[]` | NOT NULL | `'{}'::uuid[]` |  |
| 21 | `organization_ids` | 報告者の組織 | `uuid[]` | NOT NULL | `'{}'::uuid[]` |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
| `saved_queue_filters_created_within_days_check` | 検査 | `CHECK (((created_within_days >= 1) AND (created_within_days <= 365)))` |
| `saved_queue_filters_not_updated_for_days_check` | 検査 | `CHECK (((not_updated_for_days >= 1) AND (not_updated_for_days <= 365)))` |
| `saved_queue_filters_priorities_is_known` | 検査 | `CHECK ((priorities <@ ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text]))` |
| `saved_queue_filters_queue_order_is_known` | 検査 | `CHECK ((queue_order = ANY (ARRAY['RECENTLY_UPDATED'::text, 'LEAST_RECENTLY_UPDATED'::text, 'NEWEST'::text, 'OLDEST'::text, 'PRIORITY'::text, 'ORGANIZATION'::text])))` |
| `saved_queue_filters_sla_is_known` | 検査 | `CHECK ((sla = ANY (ARRAY['ANY'::text, 'AT_RISK'::text, 'BREACHED'::text])))` |
| `saved_queue_filters_statuses_is_known` | 検査 | `CHECK ((statuses <@ ARRAY['WAITING_FOR_SUPPORT'::text, 'IN_PROGRESS'::text, 'WAITING_FOR_CUSTOMER'::text, 'RESOLVED'::text, 'CLOSED'::text]))` |
| `saved_queue_filters_work_categories_is_known` | 検査 | `CHECK ((work_categories <@ ARRAY['SERVICE_REQUEST'::text, 'INCIDENT'::text, 'PROBLEM'::text, 'CHANGE'::text]))` |
| `saved_queue_filters_owner_id_fkey` | 外部キー | `FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE` |
| `saved_queue_filters_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `saved_queue_filters_owner_name_key` | 一意 |  | `btree (owner_id, name)` |
| `saved_queue_filters_pkey` | 一意 | 制約 | `btree (id)` |

## 監査ログ

### audit_entries

論理名: 監査ログ / 主題領域: 監査ログ / 作成したマイグレーション: `V31__create_audit_entries.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 記録 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `occurred_at` | 日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 3 | `actor_id` | 操作した人 | `uuid` | NOT NULL |  | FK |
| 4 | `action` | 操作 | `text` | NOT NULL |  |  |
| 5 | `subject` | 対象 | `text` | NOT NULL |  |  |
| 6 | `changes` | 変更内容 | `jsonb` | NOT NULL |  |  |

制約

| 名前 | 種類 | 定義 |
| --- | --- | --- |
<<<<<<< HEAD
| `audit_entries_action_is_known` | 検査 | `CHECK ((action = ANY (ARRAY['USER_INVITED'::text, 'ACCOUNT_CHANGED'::text, 'SIGN_UP_CHANGED'::text, 'SERVICE_DESK_RENAMED'::text, 'LOGO_CHANGED'::text, 'LOGO_REMOVED'::text, 'CUSTOMER_COMPANY_CREATED'::text, 'CUSTOMER_COMPANY_RENAMED'::text, 'CUSTOMER_COMPANY_DELETED'::text, 'ORGANIZATION_CREATED'::text, 'ORGANIZATION_RENAMED'::text, 'ORGANIZATION_DELETED'::text, 'ORGANIZATION_MOVED'::text, 'ORGANIZATION_MEMBER_ADDED'::text, 'ORGANIZATION_MEMBER_REMOVED'::text, 'PROJECT_CREATED'::text, 'PROJECT_DETAILS_CHANGED'::text, 'PORTAL_CHANGED'::text, 'CALENDAR_CHANGED'::text, 'REQUEST_TYPE_CREATED'::text, 'REQUEST_TYPE_CHANGED'::text, 'REQUEST_TYPE_DELETED'::text, 'EMAIL_CHANNEL_CHANGED'::text, 'EMAIL_CHANNEL_DELETED'::text, 'WEBHOOK_CREATED'::text, 'WEBHOOK_DELETED'::text, 'ON_CALL_CHANGED'::text, 'ON_CALL_DELETED'::text, 'ALERT_INTEGRATION_CREATED'::text, 'ALERT_INTEGRATION_DELETED'::text, 'ESCALATION_CHANGED'::text, 'TEAM_CREATED'::text, 'TEAM_CHANGED'::text, 'TEAM_DELETED'::text, 'STAFF_FIELDS_CHANGED'::text, 'SLA_METRICS_CHANGED'::text, 'PORTAL_ACCESS_CHANGED'::text, 'PROJECT_AGENTS_CHANGED'::text, 'WORKFLOW_CHANGED'::text, 'SLA_GOALS_CHANGED'::text, 'CUSTOMER_NOTICE_CHANGED'::text, 'CUSTOMER_NOTICE_RESET'::text, 'AUTOMATION_RULE_CREATED'::text, 'AUTOMATION_RULE_CHANGED'::text, 'AUTOMATION_RULE_DELETED'::text, 'ASSET_TYPE_CREATED'::text, 'ASSET_TYPE_CHANGED'::text, 'ASSET_TYPE_DELETED'::text, 'ANNOUNCEMENT_CREATED'::text, 'ANNOUNCEMENT_CHANGED'::text, 'ANNOUNCEMENT_DELETED'::text, 'SERVICE_CREATED'::text, 'SERVICE_CHANGED'::text, 'SERVICE_DELETED'::text, 'CONTRACT_CREATED'::text, 'CONTRACT_CHANGED'::text, 'CONTRACT_DELETED'::text])))` |
=======
| `audit_entries_action_is_known` | 検査 | `CHECK ((action = ANY (ARRAY['USER_INVITED'::text, 'ACCOUNT_CHANGED'::text, 'SIGN_UP_CHANGED'::text, 'SERVICE_DESK_RENAMED'::text, 'LOGO_CHANGED'::text, 'LOGO_REMOVED'::text, 'CUSTOMER_COMPANY_CREATED'::text, 'CUSTOMER_COMPANY_RENAMED'::text, 'CUSTOMER_COMPANY_DELETED'::text, 'ORGANIZATION_CREATED'::text, 'ORGANIZATION_RENAMED'::text, 'ORGANIZATION_DELETED'::text, 'ORGANIZATION_MOVED'::text, 'ORGANIZATION_MEMBER_ADDED'::text, 'ORGANIZATION_MEMBER_REMOVED'::text, 'PROJECT_CREATED'::text, 'PROJECT_DETAILS_CHANGED'::text, 'PORTAL_CHANGED'::text, 'CALENDAR_CHANGED'::text, 'REQUEST_TYPE_CREATED'::text, 'REQUEST_TYPE_CHANGED'::text, 'REQUEST_TYPE_DELETED'::text, 'EMAIL_CHANNEL_CHANGED'::text, 'EMAIL_CHANNEL_DELETED'::text, 'WEBHOOK_CREATED'::text, 'WEBHOOK_DELETED'::text, 'ON_CALL_CHANGED'::text, 'ON_CALL_DELETED'::text, 'ALERT_INTEGRATION_CREATED'::text, 'ALERT_INTEGRATION_DELETED'::text, 'ESCALATION_CHANGED'::text, 'TEAM_CREATED'::text, 'TEAM_CHANGED'::text, 'TEAM_DELETED'::text, 'STAFF_FIELDS_CHANGED'::text, 'SLA_METRICS_CHANGED'::text, 'PORTAL_ACCESS_CHANGED'::text, 'PROJECT_AGENTS_CHANGED'::text, 'WORKFLOW_CHANGED'::text, 'SLA_GOALS_CHANGED'::text, 'CUSTOMER_NOTICE_CHANGED'::text, 'CUSTOMER_NOTICE_RESET'::text, 'AUTOMATION_RULE_CREATED'::text, 'AUTOMATION_RULE_CHANGED'::text, 'AUTOMATION_RULE_DELETED'::text, 'ASSET_TYPE_CREATED'::text, 'ASSET_TYPE_CHANGED'::text, 'ASSET_TYPE_DELETED'::text, 'ANNOUNCEMENT_CREATED'::text, 'ANNOUNCEMENT_CHANGED'::text, 'ANNOUNCEMENT_DELETED'::text, 'SERVICE_CREATED'::text, 'SERVICE_CHANGED'::text, 'SERVICE_DELETED'::text])))` |
>>>>>>> origin/main
| `audit_entries_actor_id_fkey` | 外部キー | `FOREIGN KEY (actor_id) REFERENCES users(id)` |
| `audit_entries_pkey` | 主キー | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `audit_entries_actor_id_idx` |  |  | `btree (actor_id)` |
| `audit_entries_pkey` | 一意 | 制約 | `btree (id)` |
