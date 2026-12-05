# 物理設計書: 分析と監査

この文書は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は [論理設計書](../logical/analytics.md) から取る。CI はマイグレーションとこの文書が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](../README.md) にある。

## 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`work_logs`](#work_logs) | 作業時間 | 作業時間 | `V45__create_work_logs.sql` |
| [`audit_entries`](#audit_entries) | 監査ログ | 監査ログ | `V31__create_audit_entries.sql` |

## 作業時間

### work_logs

論理名: 作業時間 / 主題領域: 作業時間 / 作成したマイグレーション: `V45__create_work_logs.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 作業時間 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |
| 3 | `author_id` | 記録した人 | `uuid` | NOT NULL |  | FK |
| 4 | `minutes` | 分 | `integer` | NOT NULL |  |  |
| 5 | `worked_on` | 作業日 | `date` | NOT NULL |  |  |
| 6 | `note` | メモ | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `work_logs_minutes_fit_a_day` | 検査 |  | `CHECK (((minutes >= 1) AND (minutes <= 1440)))` |
| `work_logs_author_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (author_id) REFERENCES users(id)` |
| `work_logs_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `work_logs_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `work_logs_author_id_idx` |  |  | `btree (author_id)` |
| `work_logs_pkey` | 一意 | 制約 | `btree (id)` |
| `work_logs_request_id_idx` |  |  | `btree (request_id)` |
| `work_logs_worked_on_idx` |  |  | `btree (worked_on)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `audit_entries_action_is_known` | 検査 |  | `CHECK ((action = ANY (ARRAY['USER_INVITED'::text, 'ACCOUNT_CHANGED'::text, 'SIGN_UP_CHANGED'::text, 'SERVICE_DESK_RENAMED'::text, 'LOGO_CHANGED'::text, 'LOGO_REMOVED'::text, 'CUSTOMER_COMPANY_CREATED'::text, 'CUSTOMER_COMPANY_RENAMED'::text, 'CUSTOMER_COMPANY_DELETED'::text, 'ORGANIZATION_CREATED'::text, 'ORGANIZATION_RENAMED'::text, 'ORGANIZATION_DELETED'::text, 'ORGANIZATION_MOVED'::text, 'ORGANIZATION_MEMBER_ADDED'::text, 'ORGANIZATION_MEMBER_REMOVED'::text, 'PROJECT_CREATED'::text, 'PROJECT_DETAILS_CHANGED'::text, 'PORTAL_CHANGED'::text, 'CALENDAR_CHANGED'::text, 'REQUEST_TYPE_CREATED'::text, 'REQUEST_TYPE_CHANGED'::text, 'REQUEST_TYPE_DELETED'::text, 'EMAIL_CHANNEL_CHANGED'::text, 'EMAIL_CHANNEL_DELETED'::text, 'WEBHOOK_CREATED'::text, 'WEBHOOK_DELETED'::text, 'ON_CALL_CHANGED'::text, 'ON_CALL_DELETED'::text, 'ALERT_INTEGRATION_CREATED'::text, 'ALERT_INTEGRATION_DELETED'::text, 'ESCALATION_CHANGED'::text, 'TEAM_CREATED'::text, 'TEAM_CHANGED'::text, 'TEAM_DELETED'::text, 'STAFF_FIELDS_CHANGED'::text, 'SLA_METRICS_CHANGED'::text, 'PORTAL_ACCESS_CHANGED'::text, 'PROJECT_AGENTS_CHANGED'::text, 'WORKFLOW_CHANGED'::text, 'SLA_GOALS_CHANGED'::text, 'CUSTOMER_NOTICE_CHANGED'::text, 'CUSTOMER_NOTICE_RESET'::text, 'AUTOMATION_RULE_CREATED'::text, 'AUTOMATION_RULE_CHANGED'::text, 'AUTOMATION_RULE_DELETED'::text, 'ASSET_TYPE_CREATED'::text, 'ASSET_TYPE_CHANGED'::text, 'ASSET_TYPE_DELETED'::text, 'ANNOUNCEMENT_CREATED'::text, 'ANNOUNCEMENT_CHANGED'::text, 'ANNOUNCEMENT_DELETED'::text, 'SERVICE_CREATED'::text, 'SERVICE_CHANGED'::text, 'SERVICE_DELETED'::text, 'CONTRACT_CREATED'::text, 'CONTRACT_CHANGED'::text, 'CONTRACT_DELETED'::text])))` |
| `audit_entries_actor_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (actor_id) REFERENCES users(id)` |
| `audit_entries_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `audit_entries_actor_id_idx` |  |  | `btree (actor_id)` |
| `audit_entries_pkey` | 一意 | 制約 | `btree (id)` |
