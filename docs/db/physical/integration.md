# 物理設計書: 自動化と連携

この文書は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は [論理設計書](../logical/integration.md) から取る。CI はマイグレーションとこの文書が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](../README.md) にある。

## 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`received_mails`](#received_mails) | 受信済みのメール | 受付チャネル | `V9__create_email_channels.sql` |
| [`webhook_alerts`](#webhook_alerts) | Webhook のアラート | 受付チャネル | `V34__create_request_webhooks.sql` |
| [`customer_notice_templates`](#customer_notice_templates) | お客様への通知のひな形 | お客様への通知 | `V26__create_customer_notice_templates.sql` |
| [`automation_rules`](#automation_rules) | 自動化のルール | 自動化 | `V16__create_automation_rules.sql` |
| [`automation_runs`](#automation_runs) | 自動化の実行記録 | 自動化 | `V16__create_automation_rules.sql` |

## 受付チャネル

### received_mails

論理名: 受信済みのメール / 主題領域: 受付チャネル / 作成したマイグレーション: `V9__create_email_channels.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `message_id` | Message-ID | `text` | NOT NULL |  | PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `received_mails_pkey` | 主キー |  | `PRIMARY KEY (message_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `received_mails_pkey` | 一意 | 制約 | `btree (message_id)` |

### webhook_alerts

論理名: Webhook のアラート / 主題領域: 受付チャネル / 作成したマイグレーション: `V34__create_request_webhooks.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `webhook_id` | Webhook | `uuid` | NOT NULL |  | FK, PK |
| 2 | `alert_key` | アラートのキー | `text` | NOT NULL |  | PK |
| 3 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `webhook_alerts_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `webhook_alerts_webhook_id_fkey` | 外部キー | [`request_webhooks`](platform.md#request_webhooks) [platform] | `FOREIGN KEY (webhook_id) REFERENCES request_webhooks(id) ON DELETE CASCADE` |
| `webhook_alerts_pkey` | 主キー |  | `PRIMARY KEY (webhook_id, alert_key)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `webhook_alerts_pkey` | 一意 | 制約 | `btree (webhook_id, alert_key)` |
| `webhook_alerts_request_id_idx` |  |  | `btree (request_id)` |

## お客様への通知

### customer_notice_templates

論理名: お客様への通知のひな形 / 主題領域: お客様への通知 / 作成したマイグレーション: `V26__create_customer_notice_templates.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `event` | 出来事 | `text` | NOT NULL |  | PK |
| 3 | `enabled` | 送る | `boolean` | NOT NULL |  |  |
| 4 | `subject` | 件名 | `text` | NOT NULL |  |  |
| 5 | `body` | 本文 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `customer_notice_templates_event_is_known` | 検査 |  | `CHECK ((event = ANY (ARRAY['SUBMITTED'::text, 'REPLIED'::text, 'STATUS_CHANGED'::text])))` |
| `customer_notice_templates_project_id_fkey` | 外部キー | [`service_projects`](platform.md#service_projects) [platform] | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `customer_notice_templates_pkey` | 主キー |  | `PRIMARY KEY (project_id, event)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `customer_notice_templates_pkey` | 一意 | 制約 | `btree (project_id, event)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `automation_rules_fires_on_is_known` | 検査 |  | `CHECK ((fires_on = ANY (ARRAY['REQUEST_CREATED'::text, 'STATUS_CHANGED'::text, 'CUSTOMER_REPLIED'::text, 'COMMENT_ADDED'::text, 'PRIORITY_CHANGED'::text, 'ASSIGNEE_CHANGED'::text, 'REQUEST_IDLE'::text, 'SLA_NEARLY_BREACHED'::text])))` |
| `automation_rules_timed_triggers_wait` | 検査 |  | `CHECK (((fires_on = ANY (ARRAY['REQUEST_IDLE'::text, 'SLA_NEARLY_BREACHED'::text])) = (wait_minutes IS NOT NULL)))` |
| `automation_rules_wait_is_positive` | 検査 |  | `CHECK ((wait_minutes > 0))` |
| `automation_rules_project_id_fkey` | 外部キー | [`service_projects`](platform.md#service_projects) [platform] | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `automation_rules_pkey` | 主キー |  | `PRIMARY KEY (id)` |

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `automation_runs_outcome_is_known` | 検査 |  | `CHECK ((outcome = ANY (ARRAY['SUCCEEDED'::text, 'FAILED'::text])))` |
| `automation_runs_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `automation_runs_rule_id_fkey` | 外部キー | [`automation_rules`](#automation_rules) | `FOREIGN KEY (rule_id) REFERENCES automation_rules(id) ON DELETE CASCADE` |
| `automation_runs_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `automation_runs_pkey` | 一意 | 制約 | `btree (id)` |
| `automation_runs_request_id_idx` |  |  | `btree (request_id)` |
| `automation_runs_rule` |  |  | `btree (rule_id, created_at DESC)` |
| `automation_runs_rule_request` |  |  | `btree (rule_id, request_id, created_at)` |
