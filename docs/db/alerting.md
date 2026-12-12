# 当番とアラート (`alerting`)

監視ツールからのアラートを受け、オンコールの当番に知らせ、応答がなければエスカレーションする。バックエンドの `alerting` グループの機能 (alert、oncall) が持つ。

前半の主題領域の節が論理設計 (実体・属性・関連) で、後半の「物理設計」の節が表・列・制約・索引。サービスデスク全体の方針とドメインの一覧は [DB の設計書](README.md) にある。

このファイルは `node scripts/check-db-docs.mjs --write` が生成する。手で編集しない。実体と属性の論理名と説明はマイグレーション `R__comments.sql` の `COMMENT ON` (`<論理名>: <説明>`)、ドメインと主題領域は `scripts/db-domains.json` に書く。

## アラート

監視の連携、アラート、エスカレーションの手順と進み具合。

```mermaid
erDiagram
    alert_integrations["アラートの連携"]
    alerts["アラート"]
    escalation_steps["エスカレーションの手順"]
    alert_escalations["アラートのエスカレーション"]
    services["サービス [platform]"]
    users["利用者 [platform]"]
    service_requests["依頼 [servicedesk]"]
    departments["主管部 [platform]"]
    alerts ||--o{ alert_escalations : "アラート"
    services ||--o{ alert_integrations : "サービス"
    users |o--o{ alerts : "確認した人"
    users |o--o{ alerts : "閉じた人"
    alert_integrations |o--o{ alerts : "連携"
    service_requests |o--o{ alerts : "依頼"
    users |o--o{ alerts : "対応者"
    services ||--o{ alerts : "サービス"
    departments ||--o{ escalation_steps : "主管部"
    users |o--o{ escalation_steps : "利用者"
```

### アラートの連携 (`alert_integrations`)

監視ツールがアラートを送る受け口。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 連携 ID | `id` | |
| サービス | `service_id` | |
| 名前 | `name` | |
| トークンのハッシュ | `token_hash` | 一意 |
| 作成日時 | `created_at` | |
| 最後に受け付けた日時 | `last_received_at` | |

### アラート (`alerts`)

監視ツールなどから届いた異常の知らせ。閉じていない同じ連携・同じ別名のアラートは 1 つにまとめ、発生回数を数える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| アラート ID | `id` | |
| サービス | `service_id` | |
| 連携 | `integration_id` | 連携を消すと空になる。手で作ったアラートも空 |
| 別名 | `alias` | 同じ異常の知らせをまとめるための、送り元が付けた識別子 |
| メッセージ | `message` | |
| 説明 | `description` | |
| 優先度 | `priority` | |
| 状態 | `status` | `OPEN`・`ACKNOWLEDGED` (確認済み)・`CLOSED` |
| 発生回数 | `occurrences` | 1 以上 |
| 作成日時 | `created_at` | |
| 最後の発生日時 | `last_occurred_at` | |
| 対応者 | `responder_id` | 知らせたオンコールの当番など |
| 確認した人 | `acknowledged_by` | 確認日時と組で持つ |
| 確認日時 | `acknowledged_at` | |
| 閉じた人 | `closed_by` | |
| 閉じた日時 | `closed_at` | 状態が `CLOSED` のときだけ持つ |
| 依頼 | `request_id` | アラートから作ったインシデントの依頼 |

### エスカレーションの手順 (`escalation_steps`)

確認されないアラートを、時間が経つごとに誰に知らせるかの手順。主管部ごとに順番を持ち、主管部のすべてのサービスのアラートに効く。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 主管部 | `department_id` | |
| 順番 | `position` | 0 から |
| 経過分 | `after_minutes` | アラートの作成からこの分が経っても確認されなければ知らせる (1 から 1440) |
| 知らせる相手 | `target` | `NEXT_ON_CALL` (次の当番)・`ADMINS` (管理者)・`USER` (指定した利用者) |
| 利用者 | `user_id` | 相手が `USER` のときだけ持つ |

### アラートのエスカレーション (`alert_escalations`)

アラートについて実行済みのエスカレーションの手順。同じ手順を 2 度実行しないために覚える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| アラート | `alert_id` | |
| 手順の順番 | `position` | |

## オンコール

当番のローテーション、メンバー、代わり。

```mermaid
erDiagram
    on_call_rotations["オンコールのローテーション"]
    on_call_members["オンコールのメンバー"]
    on_call_overrides["オンコールの代わり"]
    users["利用者 [platform]"]
    departments["主管部 [platform]"]
    on_call_rotations ||--o{ on_call_members : "主管部"
    users ||--o{ on_call_members : "メンバー"
    on_call_rotations ||--o{ on_call_overrides : "主管部"
    users ||--o{ on_call_overrides : "代わりの当番"
    departments ||--o| on_call_rotations : "主管部"
```

### オンコールのローテーション (`on_call_rotations`)

主管部ごとに 1 つ。メンバーが決まった日数ずつ順番に当番を務め、主管部のすべてのサービスのアラートを受ける。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 主管部 | `department_id` | |
| 最初の交代日時 | `first_handoff` | 主管部のタイムゾーンでの日時 |
| 交代の日数 | `shift_days` | 1 から 28 |

### オンコールのメンバー (`on_call_members`)

ローテーションの当番の順番。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 主管部 | `department_id` | |
| 順番 | `position` | 0 から |
| メンバー | `user_id` | ローテーションの中で一意 |

### オンコールの代わり (`on_call_overrides`)

決まった期間だけ当番を別の人に代える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 代わり ID | `id` | |
| 主管部 | `department_id` | |
| 代わりの当番 | `user_id` | |
| 開始日時 | `starts_at` | |
| 終了日時 | `ends_at` | 開始より後 |

## 物理設計

この節は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は前半の論理設計から取る。CI はマイグレーションとこの節が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](README.md) にある。

### 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`alert_integrations`](#alert_integrations) | アラートの連携 | アラート | `V38__create_alerts.sql` |
| [`alerts`](#alerts) | アラート | アラート | `V38__create_alerts.sql` |
| [`escalation_steps`](#escalation_steps) | エスカレーションの手順 | アラート | `V39__create_escalation_steps.sql` |
| [`alert_escalations`](#alert_escalations) | アラートのエスカレーション | アラート | `V39__create_escalation_steps.sql` |
| [`on_call_rotations`](#on_call_rotations) | オンコールのローテーション | オンコール | `V37__create_on_call_rotations.sql` |
| [`on_call_members`](#on_call_members) | オンコールのメンバー | オンコール | `V37__create_on_call_rotations.sql` |
| [`on_call_overrides`](#on_call_overrides) | オンコールの代わり | オンコール | `V37__create_on_call_rotations.sql` |

### アラート の表

#### alert_integrations

論理名: アラートの連携 / 主題領域: アラート / 作成したマイグレーション: `V38__create_alerts.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 連携 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `token_hash` | トークンのハッシュ | `text` | NOT NULL |  | UQ |
| 5 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 6 | `last_received_at` | 最後に受け付けた日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `alert_integrations_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `alert_integrations_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `alert_integrations_token_hash_key` | 一意 |  | `UNIQUE (token_hash)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `alert_integrations_pkey` | 一意 | 制約 | `btree (id)` |
| `alert_integrations_service_id_idx` |  |  | `btree (service_id)` |
| `alert_integrations_token_hash_key` | 一意 | 制約 | `btree (token_hash)` |

#### alerts

論理名: アラート / 主題領域: アラート / 作成したマイグレーション: `V38__create_alerts.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | アラート ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `alerts_check` | 検査 |  | `CHECK (((status = 'CLOSED'::text) = (closed_at IS NOT NULL)))` |
| `alerts_check1` | 検査 |  | `CHECK (((acknowledged_at IS NULL) = (acknowledged_by IS NULL)))` |
| `alerts_occurrences_check` | 検査 |  | `CHECK ((occurrences >= 1))` |
| `alerts_priority_is_known` | 検査 |  | `CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text])))` |
| `alerts_status_is_known` | 検査 |  | `CHECK ((status = ANY (ARRAY['OPEN'::text, 'ACKNOWLEDGED'::text, 'CLOSED'::text])))` |
| `alerts_acknowledged_by_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (acknowledged_by) REFERENCES users(id)` |
| `alerts_closed_by_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (closed_by) REFERENCES users(id)` |
| `alerts_integration_id_fkey` | 外部キー | [`alert_integrations`](#alert_integrations) | `FOREIGN KEY (integration_id) REFERENCES alert_integrations(id) ON DELETE SET NULL (integration_id)` |
| `alerts_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE SET NULL (request_id)` |
| `alerts_responder_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (responder_id) REFERENCES users(id)` |
| `alerts_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `alerts_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `alerts_acknowledged_by_idx` |  |  | `btree (acknowledged_by)` |
| `alerts_closed_by_idx` |  |  | `btree (closed_by)` |
| `alerts_open_alias_idx` | 一意 |  | `btree (integration_id, alias) WHERE (status <> 'CLOSED'::text)` |
| `alerts_pkey` | 一意 | 制約 | `btree (id)` |
| `alerts_request_id_idx` |  |  | `btree (request_id)` |
| `alerts_responder_id_idx` |  |  | `btree (responder_id)` |
| `alerts_service_id_status_idx` |  |  | `btree (service_id, status)` |

#### escalation_steps

論理名: エスカレーションの手順 / 主題領域: アラート / 作成したマイグレーション: `V39__create_escalation_steps.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `department_id` | 主管部 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `position` | 順番 | `integer` | NOT NULL |  | PK |
| 3 | `after_minutes` | 経過分 | `integer` | NOT NULL |  |  |
| 4 | `target` | 知らせる相手 | `text` | NOT NULL |  |  |
| 5 | `user_id` | 利用者 | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `escalation_steps_after_minutes_check` | 検査 |  | `CHECK (((after_minutes >= 1) AND (after_minutes <= 1440)))` |
| `escalation_steps_check` | 検査 |  | `CHECK (((target = 'USER'::text) = (user_id IS NOT NULL)))` |
| `escalation_steps_position_check` | 検査 |  | `CHECK (("position" >= 0))` |
| `escalation_steps_target_is_known` | 検査 |  | `CHECK ((target = ANY (ARRAY['NEXT_ON_CALL'::text, 'ADMINS'::text, 'USER'::text])))` |
| `escalation_steps_department_id_fkey` | 外部キー | [`departments`](platform.md#departments) [platform] | `FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE` |
| `escalation_steps_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (user_id) REFERENCES users(id)` |
| `escalation_steps_pkey` | 主キー |  | `PRIMARY KEY (department_id, "position")` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `escalation_steps_pkey` | 一意 | 制約 | `btree (department_id, "position")` |
| `escalation_steps_user_id_idx` |  |  | `btree (user_id)` |

#### alert_escalations

論理名: アラートのエスカレーション / 主題領域: アラート / 作成したマイグレーション: `V39__create_escalation_steps.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `alert_id` | アラート | `uuid` | NOT NULL |  | FK, PK |
| 2 | `position` | 手順の順番 | `integer` | NOT NULL |  | PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `alert_escalations_position_check` | 検査 |  | `CHECK (("position" >= 0))` |
| `alert_escalations_alert_id_fkey` | 外部キー | [`alerts`](#alerts) | `FOREIGN KEY (alert_id) REFERENCES alerts(id) ON DELETE CASCADE` |
| `alert_escalations_pkey` | 主キー |  | `PRIMARY KEY (alert_id, "position")` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `alert_escalations_pkey` | 一意 | 制約 | `btree (alert_id, "position")` |

### オンコール の表

#### on_call_rotations

論理名: オンコールのローテーション / 主題領域: オンコール / 作成したマイグレーション: `V37__create_on_call_rotations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `department_id` | 主管部 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `first_handoff` | 最初の交代日時 | `timestamp without time zone` | NOT NULL |  |  |
| 3 | `shift_days` | 交代の日数 | `integer` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `on_call_rotations_shift_days_check` | 検査 |  | `CHECK (((shift_days >= 1) AND (shift_days <= 28)))` |
| `on_call_rotations_department_id_fkey` | 外部キー | [`departments`](platform.md#departments) [platform] | `FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE` |
| `on_call_rotations_pkey` | 主キー |  | `PRIMARY KEY (department_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `on_call_rotations_pkey` | 一意 | 制約 | `btree (department_id)` |

#### on_call_members

論理名: オンコールのメンバー / 主題領域: オンコール / 作成したマイグレーション: `V37__create_on_call_rotations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `department_id` | 主管部 | `uuid` | NOT NULL |  | FK, PK, UQ |
| 2 | `position` | 順番 | `integer` | NOT NULL |  | PK |
| 3 | `user_id` | メンバー | `uuid` | NOT NULL |  | FK, UQ |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `on_call_members_position_check` | 検査 |  | `CHECK (("position" >= 0))` |
| `on_call_members_department_id_fkey` | 外部キー | [`on_call_rotations`](#on_call_rotations) | `FOREIGN KEY (department_id) REFERENCES on_call_rotations(department_id) ON DELETE CASCADE` |
| `on_call_members_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (user_id) REFERENCES users(id)` |
| `on_call_members_pkey` | 主キー |  | `PRIMARY KEY (department_id, "position")` |
| `on_call_members_department_id_user_id_key` | 一意 |  | `UNIQUE (department_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `on_call_members_department_id_user_id_key` | 一意 | 制約 | `btree (department_id, user_id)` |
| `on_call_members_pkey` | 一意 | 制約 | `btree (department_id, "position")` |
| `on_call_members_user_id_idx` |  |  | `btree (user_id)` |

#### on_call_overrides

論理名: オンコールの代わり / 主題領域: オンコール / 作成したマイグレーション: `V37__create_on_call_rotations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 代わり ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `department_id` | 主管部 | `uuid` | NOT NULL |  | FK |
| 3 | `user_id` | 代わりの当番 | `uuid` | NOT NULL |  | FK |
| 4 | `starts_at` | 開始日時 | `timestamp with time zone` | NOT NULL |  |  |
| 5 | `ends_at` | 終了日時 | `timestamp with time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `on_call_overrides_check` | 検査 |  | `CHECK ((ends_at > starts_at))` |
| `on_call_overrides_department_id_fkey` | 外部キー | [`on_call_rotations`](#on_call_rotations) | `FOREIGN KEY (department_id) REFERENCES on_call_rotations(department_id) ON DELETE CASCADE` |
| `on_call_overrides_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (user_id) REFERENCES users(id)` |
| `on_call_overrides_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `on_call_overrides_department_id_idx` |  |  | `btree (department_id)` |
| `on_call_overrides_pkey` | 一意 | 制約 | `btree (id)` |
| `on_call_overrides_user_id_idx` |  |  | `btree (user_id)` |
