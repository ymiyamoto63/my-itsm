# 自動化と連携 (`integration`)

メールや Webhook による依頼の受付、お客様への通知、自動化のルール、AI アシスタントへの同期の記録。バックエンドの `integration` グループの機能 (intake、notification、automation、assistant) が持つ。

前半の主題領域の節が論理設計 (実体・属性・関連) で、後半の「物理設計」の節が表・列・制約・索引。サービスデスク全体の方針とドメインの一覧は [DB の設計書](README.md) にある。

## 受付チャネル

受け付けたメールの記録。受け口の設定は [基盤](platform.md) にある。

```mermaid
erDiagram
    received_mails["受信済みのメール"]
```

### 受信済みのメール (`received_mails`)

同じメールから依頼を 2 度作らないために、処理したメールの Message-ID を覚える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| Message-ID | `message_id` | |

## お客様への通知

お客様への通知メールのテンプレート。

```mermaid
erDiagram
    customer_notice_templates["お客様への通知のテンプレート"]
    services["サービス [platform]"]
    services ||--o{ customer_notice_templates : "サービス"
```

### お客様への通知のテンプレート (`customer_notice_templates`)

依頼の受付・返信・ステータスの変更をお客様にメールで知らせるときの文面。行がない出来事は既定の文面を使う。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| サービス | `service_id` | |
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
    services["サービス [platform]"]
    service_requests["依頼 [servicedesk]"]
    services ||--o{ automation_rules : "サービス"
    service_requests ||--o{ automation_runs : "依頼"
    automation_rules ||--o{ automation_runs : "ルール"
```

### 自動化のルール (`automation_rules`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| ルール ID | `id` | |
| サービス | `service_id` | |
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

## AI アシスタントの同期

Snowflake に最後に送った内容の控え。次の同期では、今の記事と見てよい鍵をこの控えと比べ、違う所だけを送る。Snowflake に送れなかったときは控えを変えないので、次の同期で送り直す。

```mermaid
erDiagram
    assistant_synced_documents["送った文書"]
    assistant_synced_entitlements["送った見てよい鍵"]
```

### 送った文書 (`assistant_synced_documents`)

Snowflake に送った文書 (今は記事) と、その内容の要約値。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 文書 ID | `document_id` | `ARTICLE:<記事 ID>` |
| 要約値 | `digest` | 題名・画面のパス・公開範囲の鍵・公開・本文から求めた SHA-256 |
| 送った日時 | `synced_at` | |

### 送った見てよい鍵 (`assistant_synced_entitlements`)

利用者ごとに Snowflake に送った、読める記事を決める鍵。利用者を消しても鍵を取り消せるよう、利用者への外部キーは付けない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 利用者 | `user_id` | |
| 鍵 | `audience_key` | `PUBLIC`・`STAFF`・`SERVICE:<サービス ID>`・`SERVICE:<サービス ID>/COMPANY:<顧客企業 ID>`・`SERVICE:<サービス ID>/ORG:<組織 ID>` |
| 有効期限 | `valid_to` | 契約の終了日。空なら終わりなし。Snowflake はこの日を過ぎた鍵を使わない |
| 送った日時 | `synced_at` | |

## AI アシスタントの設定

AI アシスタントを使えるかどうか。管理者が「ユーザー」の画面で切り替える。行は 1 つだけ。

```mermaid
erDiagram
    assistant_settings["AI アシスタントの設定"]
```

### AI アシスタントの設定 (`assistant_settings`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 行の印 | `id` | 常に true。行を 1 つに限る |
| 使える | `enabled` | false なら、すべての人の画面から AI アシスタントのボタンが消え、質問は 404 になる |

## 物理設計

この節は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は前半の論理設計から取る。CI はマイグレーションとこの節が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](README.md) にある。

### 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`received_mails`](#received_mails) | 受信済みのメール | 受付チャネル | `V9__create_email_channels.sql` |
| [`customer_notice_templates`](#customer_notice_templates) | お客様への通知のテンプレート | お客様への通知 | `V26__create_customer_notice_templates.sql` |
| [`automation_rules`](#automation_rules) | 自動化のルール | 自動化 | `V16__create_automation_rules.sql` |
| [`automation_runs`](#automation_runs) | 自動化の実行記録 | 自動化 | `V16__create_automation_rules.sql` |
| [`assistant_synced_documents`](#assistant_synced_documents) | 送った文書 | AI アシスタントの同期 | `V118__add_assistant_sync.sql` |
| [`assistant_synced_entitlements`](#assistant_synced_entitlements) | 送った見てよい鍵 | AI アシスタントの同期 | `V118__add_assistant_sync.sql` |
| [`assistant_settings`](#assistant_settings) | AI アシスタントの設定 | AI アシスタントの設定 | `V119__add_assistant_settings.sql` |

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

### お客様への通知 の表

#### customer_notice_templates

論理名: お客様への通知のテンプレート / 主題領域: お客様への通知 / 作成したマイグレーション: `V26__create_customer_notice_templates.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `service_id` | サービス | `uuid` | NOT NULL |  | FK, PK |
| 2 | `event` | 出来事 | `text` | NOT NULL |  | PK |
| 3 | `enabled` | 送る | `boolean` | NOT NULL |  |  |
| 4 | `subject` | 件名 | `text` | NOT NULL |  |  |
| 5 | `body` | 本文 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `customer_notice_templates_event_is_known` | 検査 |  | `CHECK ((event = ANY (ARRAY['SUBMITTED'::text, 'REPLIED'::text, 'STATUS_CHANGED'::text])))` |
| `customer_notice_templates_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `customer_notice_templates_pkey` | 主キー |  | `PRIMARY KEY (service_id, event)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `customer_notice_templates_pkey` | 一意 | 制約 | `btree (service_id, event)` |

### 自動化 の表

#### automation_rules

論理名: 自動化のルール / 主題領域: 自動化 / 作成したマイグレーション: `V16__create_automation_rules.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | ルール ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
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
| `automation_rules_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `automation_rules_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `automation_rules_pkey` | 一意 | 制約 | `btree (id)` |
| `automation_rules_service` |  |  | `btree (service_id, created_at)` |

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

### AI アシスタントの同期 の表

#### assistant_synced_documents

論理名: 送った文書 / 主題領域: AI アシスタントの同期 / 作成したマイグレーション: `V118__add_assistant_sync.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `document_id` | 文書 ID | `text` | NOT NULL |  | PK |
| 2 | `digest` | 要約値 | `text` | NOT NULL |  |  |
| 3 | `synced_at` | 送った日時 | `timestamp with time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `assistant_synced_documents_pkey` | 主キー |  | `PRIMARY KEY (document_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `assistant_synced_documents_pkey` | 一意 | 制約 | `btree (document_id)` |

#### assistant_synced_entitlements

論理名: 送った見てよい鍵 / 主題領域: AI アシスタントの同期 / 作成したマイグレーション: `V118__add_assistant_sync.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `user_id` | 利用者 | `uuid` | NOT NULL |  | PK |
| 2 | `audience_key` | 鍵 | `text` | NOT NULL |  | PK |
| 3 | `valid_to` | 有効期限 | `date` | NULL |  |  |
| 4 | `synced_at` | 送った日時 | `timestamp with time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `assistant_synced_entitlements_pkey` | 主キー |  | `PRIMARY KEY (user_id, audience_key)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `assistant_synced_entitlements_pkey` | 一意 | 制約 | `btree (user_id, audience_key)` |

### AI アシスタントの設定 の表

#### assistant_settings

論理名: AI アシスタントの設定 / 主題領域: AI アシスタントの設定 / 作成したマイグレーション: `V119__add_assistant_settings.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 行の印 | `boolean` | NOT NULL | `true` | PK |
| 2 | `enabled` | 使える | `boolean` | NOT NULL | `true` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `assistant_settings_has_one_row` | 検査 |  | `CHECK (id)` |
| `assistant_settings_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `assistant_settings_pkey` | 一意 | 制約 | `btree (id)` |
