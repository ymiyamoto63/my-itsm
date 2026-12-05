# 自動化と連携 (`integration`)

メールや Webhook による依頼の受付、お客様への通知、自動化のルール。バックエンドの `integration` グループの機能 (intake、notification、automation) が持つ。

前半の主題領域の節が論理設計 (実体・属性・関連) で、後半の「物理設計」の節が表・列・制約・索引。サービスデスク全体の方針とドメインの一覧は [DB の設計書](README.md) にある。

## 受付チャネル

メールと Webhook で受け付けた記録。受け口の設定は [基盤](platform.md) にある。

```mermaid
erDiagram
    received_mails["受信済みのメール"]
    webhook_alerts["Webhook のアラート"]
    service_requests["依頼 [servicedesk]"]
    request_webhooks["依頼の Webhook [platform]"]
    service_requests ||--o{ webhook_alerts : "依頼"
    request_webhooks ||--o{ webhook_alerts : "Webhook"
```

### 受信済みのメール (`received_mails`)

同じメールから依頼を 2 度作らないために、処理したメールの Message-ID を覚える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| Message-ID | `message_id` | |

### Webhook のアラート (`webhook_alerts`)

Webhook が送ってきたアラートのキーと、作った依頼の組。同じキーの通知は同じ依頼にまとめる。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| Webhook | `webhook_id` | |
| アラートのキー | `alert_key` | 送り元が付けた識別子 |
| 依頼 | `request_id` | |

## お客様への通知

お客様への通知メールのひな形。

```mermaid
erDiagram
    customer_notice_templates["お客様への通知のひな形"]
    support_desks["サポート窓口 [platform]"]
    support_desks ||--o{ customer_notice_templates : "サポート窓口"
```

### お客様への通知のひな形 (`customer_notice_templates`)

依頼の受付・返信・ステータスの変更をお客様にメールで知らせるときの文面。行がない出来事は既定の文面を使う。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| サポート窓口 | `support_desk_id` | |
| 出来事 | `event` | `SUBMITTED` (受付)・`REPLIED` (返信)・`STATUS_CHANGED` (ステータスの変更) |
| 送る | `enabled` | 偽ならこの出来事では知らせない |
| 件名 | `subject` | |
| 本文 | `body` | 依頼の番号などの差し込みを含む |

## 自動化

「いつ」「どんな依頼なら」「何をする」を決めたルールで、依頼の操作を自動にする。

```mermaid
erDiagram
    automation_rules["自動化のルール"]
    automation_runs["自動化の実行記録"]
    support_desks["サポート窓口 [platform]"]
    service_requests["依頼 [servicedesk]"]
    support_desks ||--o{ automation_rules : "サポート窓口"
    service_requests ||--o{ automation_runs : "依頼"
    automation_rules ||--o{ automation_runs : "ルール"
```

### 自動化のルール (`automation_rules`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| ルール ID | `id` | |
| サポート窓口 | `support_desk_id` | |
| 名前 | `name` | |
| 有効 | `enabled` | |
| きっかけ | `fires_on` | `REQUEST_CREATED` (依頼の作成)・`STATUS_CHANGED`・`COMMENT_ADDED`・`REQUEST_IDLE` (一定時間更新なし)・`SLA_NEARLY_BREACHED` (SLA の期限が近い) など。一覧はバックエンドの `Trigger` と同じ |
| 条件 | `conditions` | 依頼が満たすべき条件の一覧 |
| 操作 | `actions` | 実行する操作の一覧 |
| 作成日時 | `created_at` | |
| 待つ分 | `wait_minutes` | 時間で決まるきっかけ (`REQUEST_IDLE`・`SLA_NEARLY_BREACHED`) だけが持つ |

### 自動化の実行記録 (`automation_runs`)

ルールを依頼に対して実行した結果。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 実行 ID | `id` | |
| ルール | `rule_id` | |
| 依頼 | `request_id` | |
| 結果 | `outcome` | `SUCCEEDED` か `FAILED` |
| 詳細 | `detail` | 行った操作や失敗の理由 |
| 実行日時 | `created_at` | |

## 物理設計

この節は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は前半の論理設計から取る。CI はマイグレーションとこの節が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](README.md) にある。

### 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`received_mails`](#received_mails) | 受信済みのメール | 受付チャネル | `V9__create_email_channels.sql` |
| [`webhook_alerts`](#webhook_alerts) | Webhook のアラート | 受付チャネル | `V34__create_request_webhooks.sql` |
| [`customer_notice_templates`](#customer_notice_templates) | お客様への通知のひな形 | お客様への通知 | `V26__create_customer_notice_templates.sql` |
| [`automation_rules`](#automation_rules) | 自動化のルール | 自動化 | `V16__create_automation_rules.sql` |
| [`automation_runs`](#automation_runs) | 自動化の実行記録 | 自動化 | `V16__create_automation_rules.sql` |

### 受付チャネル の表

#### received_mails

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

#### webhook_alerts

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

### お客様への通知 の表

#### customer_notice_templates

論理名: お客様への通知のひな形 / 主題領域: お客様への通知 / 作成したマイグレーション: `V26__create_customer_notice_templates.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `support_desk_id` | サポート窓口 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `event` | 出来事 | `text` | NOT NULL |  | PK |
| 3 | `enabled` | 送る | `boolean` | NOT NULL |  |  |
| 4 | `subject` | 件名 | `text` | NOT NULL |  |  |
| 5 | `body` | 本文 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `customer_notice_templates_event_is_known` | 検査 |  | `CHECK ((event = ANY (ARRAY['SUBMITTED'::text, 'REPLIED'::text, 'STATUS_CHANGED'::text])))` |
| `customer_notice_templates_support_desk_id_fkey` | 外部キー | [`support_desks`](platform.md#support_desks) [platform] | `FOREIGN KEY (support_desk_id) REFERENCES support_desks(id) ON DELETE CASCADE` |
| `customer_notice_templates_pkey` | 主キー |  | `PRIMARY KEY (support_desk_id, event)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `customer_notice_templates_pkey` | 一意 | 制約 | `btree (support_desk_id, event)` |

### 自動化 の表

#### automation_rules

論理名: 自動化のルール / 主題領域: 自動化 / 作成したマイグレーション: `V16__create_automation_rules.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | ルール ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `support_desk_id` | サポート窓口 | `uuid` | NOT NULL |  | FK |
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
| `automation_rules_support_desk_id_fkey` | 外部キー | [`support_desks`](platform.md#support_desks) [platform] | `FOREIGN KEY (support_desk_id) REFERENCES support_desks(id) ON DELETE CASCADE` |
| `automation_rules_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `automation_rules_pkey` | 一意 | 制約 | `btree (id)` |
| `automation_rules_support_desk` |  |  | `btree (support_desk_id, created_at)` |

#### automation_runs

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
