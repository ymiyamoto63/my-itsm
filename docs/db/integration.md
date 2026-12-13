# 自動化と連携 (`integration`)

メールや Webhook による依頼の受付、お客様への通知、自動化のルール、AI アシスタントへの同期の記録、毎朝のまとめの設定。バックエンドの `integration` グループの機能 (intake、notification、automation、assistant、digest) が持つ。

前半の主題領域の節が論理設計 (実体・属性・関連) で、後半の「物理設計」の節が表・列・制約・索引。サービスデスク全体の方針とドメインの一覧は [DB の設計書](README.md) にある。

このファイルは `node scripts/check-db-docs.mjs --write` が生成する。手で編集しない。実体と属性の論理名と説明はマイグレーション `R__comments.sql` の `COMMENT ON` (`<論理名>: <説明>`)、ドメインと主題領域は `scripts/db-domains.json` に書く。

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

お客様への通知メールのテンプレートと、送信待ちのメール。

```mermaid
erDiagram
    customer_notice_templates["お客様への通知のテンプレート"]
    outgoing_mails["送信待ちのメール"]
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

### 送信待ちのメール (`outgoing_mails`)

送るメールをいったん記録し、送れたら消す。メールサーバーが応答しないなどで送れなかったメールは、待ち時間を 1 分から倍にしながら (最長 1 時間) 送り直し、10 回失敗したら諦めて、調べられるように残す。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| メール ID | `id` | |
| 宛先 | `recipient` | |
| 返信先 | `reply_to` | 無ければ送信元に返る |
| 件名 | `subject` | |
| 本文 | `body` | |
| 失敗した回数 | `attempts` | |
| 次に送る日時 | `next_attempt_at` | 送っている間は、ほかの送り直しが同じメールを送らないように先へずらす |
| 諦めた日時 | `given_up_at` | 空でなければ、もう送り直さない |

## 自動化

「いつ」「どんな依頼なら」「何をする」を決めたルールで、依頼の操作を自動にする。

```mermaid
erDiagram
    automation_rules["自動化のルール"]
    automation_runs["自動化の実行記録"]
    outgoing_webhooks["送信待ちの Webhook"]
    services["サービス [platform]"]
    service_requests["依頼 [servicedesk]"]
    services ||--o{ automation_rules : "サービス"
    service_requests ||--o{ automation_runs : "依頼"
    automation_rules ||--o{ automation_runs : "ルール"
    service_requests ||--o{ outgoing_webhooks : "依頼"
    automation_rules ||--o{ outgoing_webhooks : "ルール"
```

### 自動化のルール (`automation_rules`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| ルール ID | `id` | |
| サービス | `service_id` | |
| 名前 | `name` | |
| 有効 | `enabled` | |
| きっかけ | `fires_on` | `REQUEST_CREATED` (依頼の作成)・`STATUS_CHANGED`・`COMMENT_ADDED`・`REQUEST_IDLE` (お客様とのやり取りがないまま時間がたった)・`STATUS_UNCHANGED` (同じステータスのまま時間がたった)・`SLA_NEARLY_BREACHED` (SLA の期限が近い) など。一覧はバックエンドの `Trigger` と同じ |
| 条件 | `conditions` | 依頼が満たすべき条件の一覧 |
| 操作 | `actions` | 実行する操作の一覧 |
| 作成日時 | `created_at` | |
| 待つ量 | `delay_amount` | 時間で決まるきっかけ (`REQUEST_IDLE`・`STATUS_UNCHANGED`・`SLA_NEARLY_BREACHED`) だけが持つ。数え方が分なら分、営業日なら日 |
| 数え方 | `delay_unit` | `MINUTES` (暦の分)・`WORKING_MINUTES` (主管部の営業時間の分)・`BUSINESS_DAYS` (営業日)。`SLA_NEARLY_BREACHED` は `MINUTES` だけ |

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

### 送信待ちの Webhook (`outgoing_webhooks`)

自動化のルールが送る Webhook とチャットの通知を、ルールの変更と一緒に記録し、送れたら消す。送れなかったものは、待ち時間を 1 分から倍にしながら (最長 1 時間) 送り直し、10 回失敗したら諦めてルールの実行記録に失敗を残し、調べられるように 30 日残す。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| Webhook ID | `id` | |
| ルール | `rule_id` | 送ったルール。ルールを消すと送信待ちからも消える |
| 依頼 | `request_id` | 送るきっかけになった依頼 |
| 送り先 | `url` | |
| 本文 | `payload` | 送る JSON。送り直しでも、ルールが動いた時点の内容をそのまま送る |
| 失敗した回数 | `attempts` | |
| 次に送る日時 | `next_attempt_at` | 送っている間は、ほかの送り直しが同じ Webhook を送らないように先へずらす |
| 諦めた日時 | `given_up_at` | 空でなければ、もう送り直さない |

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

## 毎朝のまとめ

未完了の依頼の一覧を営業日の朝にメールで送る、スタッフごとの設定と、チームごとに送った日。

```mermaid
erDiagram
    staff_digests["スタッフの毎朝のまとめ"]
    team_digests["チームの毎朝のまとめ"]
    users["利用者 [platform]"]
    teams["チーム [platform]"]
    users ||--o| staff_digests : "スタッフ"
    teams ||--o| team_digests : "チーム"
```

### スタッフの毎朝のまとめ (`staff_digests`)

毎朝のまとめを受け取ると決めたスタッフの設定。行が無ければ受け取らない。利用者を消すと消える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| スタッフ | `user_id` | |
| 送る時刻 | `send_at` | 日本時間。この時刻から 1 時間の間に送る |
| 自分の担当 | `assigned` | 自分が担当者の未完了の依頼を含めるか |
| チームの未割り当て | `team_unassigned` | 自分のチームの、担当者のいない未完了の依頼を含めるか |
| SLA の期限 | `sla` | 上の 2 つのうち SLA の期限を過ぎた・近い依頼を先頭の欄に分けるか。3 つのうち 1 つ以上は真 |
| 送った日 | `sent_on` | 最後にまとめを確かめた日 (日本時間)。同じ日に 2 度送らないために使う。0 件で送らなかった日も入る |

### チームの毎朝のまとめ (`team_digests`)

チームのまとめの宛先 (teams.digest_address) に送った日。チームを消すと消える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| チーム | `team_id` | |
| 送った日 | `sent_on` | 最後にまとめを確かめた日 (日本時間)。0 件で送らなかった日も入る |

## 物理設計

この節は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は前半の論理設計から取る。CI はマイグレーションとこの節が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](README.md) にある。

### 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`received_mails`](#received_mails) | 受信済みのメール | 受付チャネル | `V1__init.sql` |
| [`customer_notice_templates`](#customer_notice_templates) | お客様への通知のテンプレート | お客様への通知 | `V1__init.sql` |
| [`outgoing_mails`](#outgoing_mails) | 送信待ちのメール | お客様への通知 | `V1__init.sql` |
| [`automation_rules`](#automation_rules) | 自動化のルール | 自動化 | `V1__init.sql` |
| [`automation_runs`](#automation_runs) | 自動化の実行記録 | 自動化 | `V1__init.sql` |
| [`outgoing_webhooks`](#outgoing_webhooks) | 送信待ちの Webhook | 自動化 | `V2__outgoing_webhooks.sql` |
| [`assistant_settings`](#assistant_settings) | AI アシスタントの設定 | AI アシスタントの設定 | `V1__init.sql` |
| [`staff_digests`](#staff_digests) | スタッフの毎朝のまとめ | 毎朝のまとめ | `V1__init.sql` |
| [`team_digests`](#team_digests) | チームの毎朝のまとめ | 毎朝のまとめ | `V1__init.sql` |

### 受付チャネル の表

#### received_mails

論理名: 受信済みのメール / 主題領域: 受付チャネル / 作成したマイグレーション: `V1__init.sql`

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

論理名: お客様への通知のテンプレート / 主題領域: お客様への通知 / 作成したマイグレーション: `V1__init.sql`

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

#### outgoing_mails

論理名: 送信待ちのメール / 主題領域: お客様への通知 / 作成したマイグレーション: `V1__init.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | メール ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `recipient` | 宛先 | `text` | NOT NULL |  |  |
| 3 | `reply_to` | 返信先 | `text` | NULL |  |  |
| 4 | `subject` | 件名 | `text` | NOT NULL |  |  |
| 5 | `body` | 本文 | `text` | NOT NULL |  |  |
| 6 | `attempts` | 失敗した回数 | `integer` | NOT NULL |  |  |
| 7 | `next_attempt_at` | 次に送る日時 | `timestamp with time zone` | NOT NULL |  |  |
| 8 | `given_up_at` | 諦めた日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `outgoing_mails_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `outgoing_mails_due_idx` |  |  | `btree (next_attempt_at) WHERE (given_up_at IS NULL)` |
| `outgoing_mails_pkey` | 一意 | 制約 | `btree (id)` |

### 自動化 の表

#### automation_rules

論理名: 自動化のルール / 主題領域: 自動化 / 作成したマイグレーション: `V1__init.sql`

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
| 9 | `delay_amount` | 待つ量 | `integer` | NULL |  |  |
| 10 | `delay_unit` | 数え方 | `text` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `automation_rules_delay_is_positive` | 検査 |  | `CHECK ((delay_amount > 0))` |
| `automation_rules_delay_unit_is_known` | 検査 |  | `CHECK ((delay_unit = ANY (ARRAY['MINUTES'::text, 'WORKING_MINUTES'::text, 'BUSINESS_DAYS'::text])))` |
| `automation_rules_fires_on_is_known` | 検査 |  | `CHECK ((fires_on = ANY (ARRAY['REQUEST_CREATED'::text, 'STATUS_CHANGED'::text, 'CUSTOMER_REPLIED'::text, 'COMMENT_ADDED'::text, 'PRIORITY_CHANGED'::text, 'ASSIGNEE_CHANGED'::text, 'REQUEST_IDLE'::text, 'STATUS_UNCHANGED'::text, 'SLA_NEARLY_BREACHED'::text])))` |
| `automation_rules_sla_delays_in_minutes` | 検査 |  | `CHECK (((fires_on <> 'SLA_NEARLY_BREACHED'::text) OR (delay_unit = 'MINUTES'::text)))` |
| `automation_rules_timed_triggers_have_a_delay` | 検査 |  | `CHECK ((((fires_on = ANY (ARRAY['REQUEST_IDLE'::text, 'STATUS_UNCHANGED'::text, 'SLA_NEARLY_BREACHED'::text])) = (delay_amount IS NOT NULL)) AND ((delay_amount IS NULL) = (delay_unit IS NULL))))` |
| `automation_rules_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `automation_rules_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `automation_rules_pkey` | 一意 | 制約 | `btree (id)` |
| `automation_rules_service` |  |  | `btree (service_id, created_at)` |

#### automation_runs

論理名: 自動化の実行記録 / 主題領域: 自動化 / 作成したマイグレーション: `V1__init.sql`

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

#### outgoing_webhooks

論理名: 送信待ちの Webhook / 主題領域: 自動化 / 作成したマイグレーション: `V2__outgoing_webhooks.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | Webhook ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `rule_id` | ルール | `uuid` | NOT NULL |  | FK |
| 3 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |
| 4 | `url` | 送り先 | `text` | NOT NULL |  |  |
| 5 | `payload` | 本文 | `text` | NOT NULL |  |  |
| 6 | `attempts` | 失敗した回数 | `integer` | NOT NULL |  |  |
| 7 | `next_attempt_at` | 次に送る日時 | `timestamp with time zone` | NOT NULL |  |  |
| 8 | `given_up_at` | 諦めた日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `outgoing_webhooks_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `outgoing_webhooks_rule_id_fkey` | 外部キー | [`automation_rules`](#automation_rules) | `FOREIGN KEY (rule_id) REFERENCES automation_rules(id) ON DELETE CASCADE` |
| `outgoing_webhooks_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `outgoing_webhooks_due_idx` |  |  | `btree (next_attempt_at) WHERE (given_up_at IS NULL)` |
| `outgoing_webhooks_pkey` | 一意 | 制約 | `btree (id)` |
| `outgoing_webhooks_request_id_idx` |  |  | `btree (request_id)` |
| `outgoing_webhooks_rule_id_idx` |  |  | `btree (rule_id)` |

### AI アシスタントの設定 の表

#### assistant_settings

論理名: AI アシスタントの設定 / 主題領域: AI アシスタントの設定 / 作成したマイグレーション: `V1__init.sql`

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

### 毎朝のまとめ の表

#### staff_digests

論理名: スタッフの毎朝のまとめ / 主題領域: 毎朝のまとめ / 作成したマイグレーション: `V1__init.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `user_id` | スタッフ | `uuid` | NOT NULL |  | FK, PK |
| 2 | `send_at` | 送る時刻 | `time without time zone` | NOT NULL |  |  |
| 3 | `assigned` | 自分の担当 | `boolean` | NOT NULL |  |  |
| 4 | `team_unassigned` | チームの未割り当て | `boolean` | NOT NULL |  |  |
| 5 | `sla` | SLA の期限 | `boolean` | NOT NULL |  |  |
| 6 | `sent_on` | 送った日 | `date` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `staff_digests_have_a_section` | 検査 |  | `CHECK ((assigned OR team_unassigned OR sla))` |
| `staff_digests_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `staff_digests_pkey` | 主キー |  | `PRIMARY KEY (user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `staff_digests_pkey` | 一意 | 制約 | `btree (user_id)` |

#### team_digests

論理名: チームの毎朝のまとめ / 主題領域: 毎朝のまとめ / 作成したマイグレーション: `V1__init.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `team_id` | チーム | `uuid` | NOT NULL |  | FK, PK |
| 2 | `sent_on` | 送った日 | `date` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `team_digests_team_id_fkey` | 外部キー | [`teams`](platform.md#teams) [platform] | `FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE` |
| `team_digests_pkey` | 主キー |  | `PRIMARY KEY (team_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `team_digests_pkey` | 一意 | 制約 | `btree (team_id)` |
