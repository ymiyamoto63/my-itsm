# 物理設計書: 当番とアラート

この文書は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は [論理設計書](../logical/alerting.md) から取る。CI はマイグレーションとこの文書が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](../README.md) にある。

## 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`alert_integrations`](#alert_integrations) | アラートの連携 | アラート | `V38__create_alerts.sql` |
| [`alerts`](#alerts) | アラート | アラート | `V38__create_alerts.sql` |
| [`escalation_steps`](#escalation_steps) | エスカレーションの手順 | アラート | `V39__create_escalation_steps.sql` |
| [`alert_escalations`](#alert_escalations) | アラートのエスカレーション | アラート | `V39__create_escalation_steps.sql` |
| [`on_call_rotations`](#on_call_rotations) | オンコールのローテーション | オンコール | `V37__create_on_call_rotations.sql` |
| [`on_call_members`](#on_call_members) | オンコールのメンバー | オンコール | `V37__create_on_call_rotations.sql` |
| [`on_call_overrides`](#on_call_overrides) | オンコールの代わり | オンコール | `V37__create_on_call_rotations.sql` |

## アラート

### alert_integrations

論理名: アラートの連携 / 主題領域: アラート / 作成したマイグレーション: `V38__create_alerts.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 連携 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `token_hash` | トークンのハッシュ | `text` | NOT NULL |  | UQ |
| 5 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 6 | `last_received_at` | 最後に受け付けた日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `alert_integrations_project_id_fkey` | 外部キー | [`service_projects`](platform.md#service_projects) [platform] | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `alert_integrations_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `alert_integrations_token_hash_key` | 一意 |  | `UNIQUE (token_hash)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `alert_integrations_pkey` | 一意 | 制約 | `btree (id)` |
| `alert_integrations_project_id_idx` |  |  | `btree (project_id)` |
| `alert_integrations_token_hash_key` | 一意 | 制約 | `btree (token_hash)` |

### alerts

論理名: アラート / 主題領域: アラート / 作成したマイグレーション: `V38__create_alerts.sql`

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
| `alerts_project_id_fkey` | 外部キー | [`service_projects`](platform.md#service_projects) [platform] | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `alerts_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE SET NULL (request_id)` |
| `alerts_responder_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (responder_id) REFERENCES users(id)` |
| `alerts_pkey` | 主キー |  | `PRIMARY KEY (id)` |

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

論理名: エスカレーションの手順 / 主題領域: アラート / 作成したマイグレーション: `V39__create_escalation_steps.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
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
| `escalation_steps_project_id_fkey` | 外部キー | [`service_projects`](platform.md#service_projects) [platform] | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `escalation_steps_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (user_id) REFERENCES users(id)` |
| `escalation_steps_pkey` | 主キー |  | `PRIMARY KEY (project_id, "position")` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `escalation_steps_pkey` | 一意 | 制約 | `btree (project_id, "position")` |
| `escalation_steps_user_id_idx` |  |  | `btree (user_id)` |

### alert_escalations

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

## オンコール

### on_call_rotations

論理名: オンコールのローテーション / 主題領域: オンコール / 作成したマイグレーション: `V37__create_on_call_rotations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK |
| 2 | `first_handoff` | 最初の交代日時 | `timestamp without time zone` | NOT NULL |  |  |
| 3 | `shift_days` | 交代の日数 | `integer` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `on_call_rotations_shift_days_check` | 検査 |  | `CHECK (((shift_days >= 1) AND (shift_days <= 28)))` |
| `on_call_rotations_project_id_fkey` | 外部キー | [`service_projects`](platform.md#service_projects) [platform] | `FOREIGN KEY (project_id) REFERENCES service_projects(id) ON DELETE CASCADE` |
| `on_call_rotations_pkey` | 主キー |  | `PRIMARY KEY (project_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `on_call_rotations_pkey` | 一意 | 制約 | `btree (project_id)` |

### on_call_members

論理名: オンコールのメンバー / 主題領域: オンコール / 作成したマイグレーション: `V37__create_on_call_rotations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK, PK, UQ |
| 2 | `position` | 順番 | `integer` | NOT NULL |  | PK |
| 3 | `user_id` | メンバー | `uuid` | NOT NULL |  | FK, UQ |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `on_call_members_position_check` | 検査 |  | `CHECK (("position" >= 0))` |
| `on_call_members_project_id_fkey` | 外部キー | [`on_call_rotations`](#on_call_rotations) | `FOREIGN KEY (project_id) REFERENCES on_call_rotations(project_id) ON DELETE CASCADE` |
| `on_call_members_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (user_id) REFERENCES users(id)` |
| `on_call_members_pkey` | 主キー |  | `PRIMARY KEY (project_id, "position")` |
| `on_call_members_project_id_user_id_key` | 一意 |  | `UNIQUE (project_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `on_call_members_pkey` | 一意 | 制約 | `btree (project_id, "position")` |
| `on_call_members_project_id_user_id_key` | 一意 | 制約 | `btree (project_id, user_id)` |
| `on_call_members_user_id_idx` |  |  | `btree (user_id)` |

### on_call_overrides

論理名: オンコールの代わり / 主題領域: オンコール / 作成したマイグレーション: `V37__create_on_call_rotations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 代わり ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `project_id` | プロジェクト | `uuid` | NOT NULL |  | FK |
| 3 | `user_id` | 代わりの当番 | `uuid` | NOT NULL |  | FK |
| 4 | `starts_at` | 開始日時 | `timestamp with time zone` | NOT NULL |  |  |
| 5 | `ends_at` | 終了日時 | `timestamp with time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `on_call_overrides_check` | 検査 |  | `CHECK ((ends_at > starts_at))` |
| `on_call_overrides_project_id_fkey` | 外部キー | [`on_call_rotations`](#on_call_rotations) | `FOREIGN KEY (project_id) REFERENCES on_call_rotations(project_id) ON DELETE CASCADE` |
| `on_call_overrides_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (user_id) REFERENCES users(id)` |
| `on_call_overrides_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `on_call_overrides_pkey` | 一意 | 制約 | `btree (id)` |
| `on_call_overrides_project_id_idx` |  |  | `btree (project_id)` |
| `on_call_overrides_user_id_idx` |  |  | `btree (user_id)` |
