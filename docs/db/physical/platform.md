# 物理設計書: 基盤

この文書は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は [論理設計書](../logical/platform.md) から取る。CI はマイグレーションとこの文書が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](../README.md) にある。

## 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`users`](#users) | 利用者 | 利用者と組織 | `V2__create_users.sql` |
| [`password_setup_tokens`](#password_setup_tokens) | パスワード設定トークン | 利用者と組織 | `V29__add_account_management.sql` |
| [`api_tokens`](#api_tokens) | API トークン | 利用者と組織 | `V33__create_api_tokens.sql` |
| [`customer_companies`](#customer_companies) | 顧客企業 | 利用者と組織 | `V88__add_customer_companies.sql` |
| [`organizations`](#organizations) | 組織 | 利用者と組織 | `V11__create_organizations.sql` |
| [`organization_members`](#organization_members) | 組織のメンバー | 利用者と組織 | `V11__create_organizations.sql` |
| [`sign_up_settings`](#sign_up_settings) | お客様の登録の設定 | 利用者と組織 | `V76__add_tenant_name_and_logo.sql` |
| [`branding`](#branding) | サービスデスクの設定 | 利用者と組織 | `V86__serve_every_customer_from_one_service_desk.sql` |
| [`logos`](#logos) | ロゴ | 利用者と組織 | `V86__serve_every_customer_from_one_service_desk.sql` |
| [`service_projects`](#service_projects) | サービスプロジェクト | サービスプロジェクト | `V3__create_service_projects.sql` |
| [`project_agents`](#project_agents) | プロジェクトのエージェント | サービスプロジェクト | `V63__add_project_agents.sql` |
| [`request_types`](#request_types) | 依頼タイプ | 依頼タイプとフィールド | `V3__create_service_projects.sql` |
| [`request_type_fields`](#request_type_fields) | 依頼タイプのフィールド | 依頼タイプとフィールド | `V3__create_service_projects.sql` |
| [`workflow_statuses`](#workflow_statuses) | ステータス | ワークフロー | `V12__create_workflows.sql` |
| [`workflow_transitions`](#workflow_transitions) | ステータスの遷移 | ワークフロー | `V12__create_workflows.sql` |
| [`workflow_status_approvers`](#workflow_status_approvers) | ステータスの承認者 | ワークフロー | `V13__create_approvals.sql` |
| [`teams`](#teams) | チーム | チーム | `V47__create_teams.sql` |
| [`team_members`](#team_members) | チームのメンバー | チーム | `V47__create_teams.sql` |
| [`request_type_teams`](#request_type_teams) | 依頼タイプの担当チーム | チーム | `V49__create_request_type_teams.sql` |
| [`project_calendars`](#project_calendars) | 営業カレンダー | 営業時間 | `V7__create_business_calendars.sql` |
| [`project_working_hours`](#project_working_hours) | 営業時間 | 営業時間 | `V7__create_business_calendars.sql` |
| [`project_holidays`](#project_holidays) | 祝日 | 営業時間 | `V7__create_business_calendars.sql` |
| [`project_email_channels`](#project_email_channels) | メールの受付窓口 | 受付チャネルの設定 | `V9__create_email_channels.sql` |
| [`request_webhooks`](#request_webhooks) | 依頼の Webhook | 受付チャネルの設定 | `V34__create_request_webhooks.sql` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `users_email_is_lowercase` | 検査 |  | `CHECK ((email = lower(email)))` |
| `users_role_is_known` | 検査 |  | `CHECK ((role = ANY (ARRAY['CUSTOMER'::text, 'AGENT'::text, 'ADMIN'::text])))` |
| `users_pkey` | 主キー |  | `PRIMARY KEY (id)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `password_setup_tokens_user_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `password_setup_tokens_pkey` | 主キー |  | `PRIMARY KEY (token_hash)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `api_tokens_user_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `api_tokens_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `api_tokens_token_hash_key` | 一意 |  | `UNIQUE (token_hash)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `customer_companies_pkey` | 主キー |  | `PRIMARY KEY (id)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `organizations_company_id_fkey` | 外部キー | [`customer_companies`](#customer_companies) | `FOREIGN KEY (company_id) REFERENCES customer_companies(id)` |
| `organizations_pkey` | 主キー |  | `PRIMARY KEY (id)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `organization_members_organization_id_fkey` | 外部キー | [`organizations`](#organizations) | `FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE` |
| `organization_members_user_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `organization_members_pkey` | 主キー |  | `PRIMARY KEY (organization_id, user_id)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `sign_up_settings_has_one_row` | 検査 |  | `CHECK (id)` |
| `sign_up_settings_pkey` | 主キー |  | `PRIMARY KEY (id)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `branding_has_one_row` | 検査 |  | `CHECK (id)` |
| `branding_name_is_not_blank` | 検査 |  | `CHECK ((btrim(name) <> ''::text))` |
| `branding_pkey` | 主キー |  | `PRIMARY KEY (id)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `logos_has_one_row` | 検査 |  | `CHECK (id)` |
| `logos_pkey` | 主キー |  | `PRIMARY KEY (id)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `service_projects_agent_access_is_known` | 検査 |  | `CHECK ((agent_access = ANY (ARRAY['ALL_AGENTS'::text, 'LISTED'::text])))` |
| `service_projects_key_shape` | 検査 |  | `CHECK ((key ~ '^[A-Z][A-Z0-9]{1,9}$'::text))` |
| `service_projects_portal_access_is_known` | 検査 |  | `CHECK ((portal_access = ANY (ARRAY['EVERYONE'::text, 'CONTRACTED'::text])))` |
| `service_projects_portal_color_is_known` | 検査 |  | `CHECK ((portal_color = ANY (ARRAY['BLUE'::text, 'TEAL'::text, 'GREEN'::text, 'VIOLET'::text, 'ROSE'::text, 'AMBER'::text])))` |
| `service_projects_pkey` | 主キー |  | `PRIMARY KEY (id)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `project_agents_project_id_fkey` | 外部キー | [`service_projects`](#service_projects) | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `project_agents_user_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `project_agents_pkey` | 主キー |  | `PRIMARY KEY (project_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `project_agents_pkey` | 一意 | 制約 | `btree (project_id, user_id)` |
| `project_agents_user_id_idx` |  |  | `btree (user_id)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_types_standard_change_is_a_change` | 検査 |  | `CHECK (((NOT standard_change) OR (work_category = 'CHANGE'::text)))` |
| `request_types_work_category_is_known` | 検査 |  | `CHECK ((work_category = ANY (ARRAY['SERVICE_REQUEST'::text, 'INCIDENT'::text, 'PROBLEM'::text, 'CHANGE'::text])))` |
| `request_types_project_id_fkey` | 外部キー | [`service_projects`](#service_projects) | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `request_types_pkey` | 主キー |  | `PRIMARY KEY (id)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_type_fields_condition_is_whole` | 検査 |  | `CHECK (((shown_when_position IS NULL) = (shown_when_option IS NULL)))` |
| `request_type_fields_condition_looks_back` | 検査 |  | `CHECK (((shown_when_position IS NULL) OR ((shown_when_position >= 0) AND (shown_when_position < "position"))))` |
| `request_type_fields_kind_is_known` | 検査 |  | `CHECK ((kind = ANY (ARRAY['SHORT_TEXT'::text, 'LONG_TEXT'::text, 'SELECT'::text, 'MULTI_SELECT'::text, 'DATE'::text, 'NUMBER'::text, 'CHECKBOX'::text, 'USER'::text])))` |
| `request_type_fields_options_only_for_select` | 検査 |  | `CHECK (((kind = ANY (ARRAY['SELECT'::text, 'MULTI_SELECT'::text])) = (cardinality(options) > 0)))` |
| `request_type_fields_request_type_id_fkey` | 外部キー | [`request_types`](#request_types) | `FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE` |
| `request_type_fields_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_type_fields_pkey` | 一意 | 制約 | `btree (id)` |
| `request_type_fields_request_type_id` |  |  | `btree (request_type_id, "position")` |

## ワークフロー

### workflow_statuses

論理名: ステータス / 主題領域: ワークフロー / 作成したマイグレーション: `V12__create_workflows.sql`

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `workflow_statuses_approval_has_both_outcomes` | 検査 |  | `CHECK (((approved_status_id IS NULL) = (declined_status_id IS NULL)))` |
| `workflow_statuses_approval_moves_on` | 検査 |  | `CHECK (((approved_status_id <> id) AND (declined_status_id <> id)))` |
| `workflow_statuses_approval_scope_is_known` | 検査 |  | `CHECK ((approval_scope = ANY (ARRAY['EVERY_REQUEST'::text, 'HIGH_RISK_CHANGES'::text])))` |
| `workflow_statuses_approvals_needed_in_range` | 検査 |  | `CHECK (((approvals_needed >= 1) AND (approvals_needed <= 10)))` |
| `workflow_statuses_category_is_known` | 検査 |  | `CHECK ((category = ANY (ARRAY['WAITING_FOR_SUPPORT'::text, 'IN_PROGRESS'::text, 'WAITING_FOR_CUSTOMER'::text, 'RESOLVED'::text, 'CLOSED'::text])))` |
| `workflow_statuses_initial_waits_for_support` | 検査 |  | `CHECK (((NOT initial) OR (category = 'WAITING_FOR_SUPPORT'::text)))` |
| `workflow_statuses_approved_in_same_project` | 外部キー | [`workflow_statuses`](#workflow_statuses) | `FOREIGN KEY (approved_status_id, project_id) REFERENCES workflow_statuses(id, project_id)` |
| `workflow_statuses_declined_in_same_project` | 外部キー | [`workflow_statuses`](#workflow_statuses) | `FOREIGN KEY (declined_status_id, project_id) REFERENCES workflow_statuses(id, project_id)` |
| `workflow_statuses_project_id_fkey` | 外部キー | [`service_projects`](#service_projects) | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `workflow_statuses_pkey` | 主キー |  | `PRIMARY KEY (id)` |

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

論理名: ステータスの遷移 / 主題領域: ワークフロー / 作成したマイグレーション: `V12__create_workflows.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK |
| 2 | `from_status_id` | 遷移元 | `uuid` | NOT NULL |  | FK, PK |
| 3 | `to_status_id` | 遷移先 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `workflow_transitions_move_somewhere` | 検査 |  | `CHECK ((from_status_id <> to_status_id))` |
| `workflow_transitions_from_status_id_project_id_fkey` | 外部キー | [`workflow_statuses`](#workflow_statuses) | `FOREIGN KEY (from_status_id, project_id) REFERENCES workflow_statuses(id, project_id) ON DELETE CASCADE` |
| `workflow_transitions_to_status_id_project_id_fkey` | 外部キー | [`workflow_statuses`](#workflow_statuses) | `FOREIGN KEY (to_status_id, project_id) REFERENCES workflow_statuses(id, project_id) ON DELETE CASCADE` |
| `workflow_transitions_pkey` | 主キー |  | `PRIMARY KEY (from_status_id, to_status_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `workflow_transitions_from_status_id_project_id_idx` |  |  | `btree (from_status_id, project_id)` |
| `workflow_transitions_pkey` | 一意 | 制約 | `btree (from_status_id, to_status_id)` |
| `workflow_transitions_project` |  |  | `btree (project_id)` |
| `workflow_transitions_to_status_id_project_id_idx` |  |  | `btree (to_status_id, project_id)` |

### workflow_status_approvers

論理名: ステータスの承認者 / 主題領域: ワークフロー / 作成したマイグレーション: `V13__create_approvals.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `status_id` | ステータス | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 承認者 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `workflow_status_approvers_status_id_fkey` | 外部キー | [`workflow_statuses`](#workflow_statuses) | `FOREIGN KEY (status_id) REFERENCES workflow_statuses(id) ON DELETE CASCADE` |
| `workflow_status_approvers_user_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `workflow_status_approvers_pkey` | 主キー |  | `PRIMARY KEY (status_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `workflow_status_approvers_pkey` | 一意 | 制約 | `btree (status_id, user_id)` |
| `workflow_status_approvers_user_id_idx` |  |  | `btree (user_id)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `teams_assignment_is_known` | 検査 |  | `CHECK ((assignment = ANY (ARRAY['MANUAL'::text, 'ROUND_ROBIN'::text, 'FEWEST_OPEN'::text])))` |
| `teams_last_assigned_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (last_assigned_id) REFERENCES users(id) ON DELETE SET NULL (last_assigned_id)` |
| `teams_project_id_fkey` | 外部キー | [`service_projects`](#service_projects) | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `teams_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `teams_project_id_name_key` | 一意 |  | `UNIQUE (project_id, name)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `team_members_team_id_fkey` | 外部キー | [`teams`](#teams) | `FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE` |
| `team_members_user_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `team_members_pkey` | 主キー |  | `PRIMARY KEY (team_id, user_id)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_type_teams_request_type_id_fkey` | 外部キー | [`request_types`](#request_types) | `FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE` |
| `request_type_teams_team_id_fkey` | 外部キー | [`teams`](#teams) | `FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE` |
| `request_type_teams_pkey` | 主キー |  | `PRIMARY KEY (request_type_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_type_teams_pkey` | 一意 | 制約 | `btree (request_type_id)` |
| `request_type_teams_team_id_idx` |  |  | `btree (team_id)` |

## 営業時間

### project_calendars

論理名: 営業カレンダー / 主題領域: 営業時間 / 作成したマイグレーション: `V7__create_business_calendars.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `time_zone` | タイムゾーン | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `project_calendars_project_id_fkey` | 外部キー | [`service_projects`](#service_projects) | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `project_calendars_pkey` | 主キー |  | `PRIMARY KEY (project_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `project_calendars_pkey` | 一意 | 制約 | `btree (project_id)` |

### project_working_hours

論理名: 営業時間 / 主題領域: 営業時間 / 作成したマイグレーション: `V7__create_business_calendars.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `day_of_week` | 曜日 | `text` | NOT NULL |  | PK |
| 3 | `start_time` | 開始時刻 | `time without time zone` | NOT NULL |  |  |
| 4 | `end_time` | 終了時刻 | `time without time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `project_working_hours_day_of_week_is_known` | 検査 |  | `CHECK ((day_of_week = ANY (ARRAY['MONDAY'::text, 'TUESDAY'::text, 'WEDNESDAY'::text, 'THURSDAY'::text, 'FRIDAY'::text, 'SATURDAY'::text, 'SUNDAY'::text])))` |
| `project_working_hours_start_before_end` | 検査 |  | `CHECK ((start_time < end_time))` |
| `project_working_hours_project_id_fkey` | 外部キー | [`project_calendars`](#project_calendars) | `FOREIGN KEY (project_id) REFERENCES project_calendars(project_id) ON DELETE CASCADE` |
| `project_working_hours_pkey` | 主キー |  | `PRIMARY KEY (project_id, day_of_week)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `project_working_hours_pkey` | 一意 | 制約 | `btree (project_id, day_of_week)` |

### project_holidays

論理名: 祝日 / 主題領域: 営業時間 / 作成したマイグレーション: `V7__create_business_calendars.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `date` | 日付 | `date` | NOT NULL |  | PK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `project_holidays_project_id_fkey` | 外部キー | [`project_calendars`](#project_calendars) | `FOREIGN KEY (project_id) REFERENCES project_calendars(project_id) ON DELETE CASCADE` |
| `project_holidays_pkey` | 主キー |  | `PRIMARY KEY (project_id, date)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `project_holidays_pkey` | 一意 | 制約 | `btree (project_id, date)` |

## 受付チャネルの設定

### project_email_channels

論理名: メールの受付窓口 / 主題領域: 受付チャネルの設定 / 作成したマイグレーション: `V9__create_email_channels.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `address` | アドレス | `text` | NOT NULL |  |  |
| 3 | `request_type_id` | 依頼タイプ | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `project_email_channels_address_is_lowercase` | 検査 |  | `CHECK ((address = lower(address)))` |
| `project_email_channels_project_id_fkey` | 外部キー | [`service_projects`](#service_projects) | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `project_email_channels_request_type_in_same_project` | 外部キー | [`request_types`](#request_types) | `FOREIGN KEY (request_type_id, project_id) REFERENCES request_types(id, project_id)` |
| `project_email_channels_pkey` | 主キー |  | `PRIMARY KEY (project_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `project_email_channels_address_key` | 一意 |  | `btree (address)` |
| `project_email_channels_pkey` | 一意 | 制約 | `btree (project_id)` |
| `project_email_channels_request_type_in_same_project_idx` |  |  | `btree (request_type_id, project_id)` |

### request_webhooks

論理名: 依頼の Webhook / 主題領域: 受付チャネルの設定 / 作成したマイグレーション: `V34__create_request_webhooks.sql`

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_webhooks_project_id_fkey` | 外部キー | [`service_projects`](#service_projects) | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `request_webhooks_reporter_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (reporter_id) REFERENCES users(id)` |
| `request_webhooks_request_type_in_same_project` | 外部キー | [`request_types`](#request_types) | `FOREIGN KEY (request_type_id, project_id) REFERENCES request_types(id, project_id)` |
| `request_webhooks_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `request_webhooks_token_hash_key` | 一意 |  | `UNIQUE (token_hash)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_webhooks_pkey` | 一意 | 制約 | `btree (id)` |
| `request_webhooks_project_id_idx` |  |  | `btree (project_id)` |
| `request_webhooks_reporter_id_idx` |  |  | `btree (reporter_id)` |
| `request_webhooks_request_type_in_same_project_idx` |  |  | `btree (request_type_id, project_id)` |
| `request_webhooks_token_hash_key` | 一意 | 制約 | `btree (token_hash)` |
