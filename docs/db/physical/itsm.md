# 物理設計書: ITSM

この文書は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は [論理設計書](../logical/itsm.md) から取る。CI はマイグレーションとこの文書が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](../README.md) にある。

## 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`major_incidents`](#major_incidents) | 重大インシデント | 重大インシデント・問題・変更 | `V55__create_major_incidents.sql` |
| [`problem_records`](#problem_records) | 問題の記録 | 重大インシデント・問題・変更 | `V66__create_problem_records.sql` |
| [`change_records`](#change_records) | 変更の記録 | 重大インシデント・問題・変更 | `V69__add_change_records.sql` |
| [`request_services`](#request_services) | 依頼の影響するサービス | 影響するサービス | `V54__create_request_services.sql` |

## 重大インシデント・問題・変更

### major_incidents

論理名: 重大インシデント / 主題領域: 重大インシデント・問題・変更 / 作成したマイグレーション: `V55__create_major_incidents.sql`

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

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `major_incidents_review_is_whole` | 検査 |  | `CHECK ((((cause IS NULL) AND (actions IS NULL) AND (reviewed_at IS NULL) AND (reviewed_by IS NULL)) OR ((cause IS NOT NULL) AND (actions IS NOT NULL) AND (reviewed_at IS NOT NULL) AND (reviewed_by IS NOT NULL))))` |
| `major_incidents_declared_by_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (declared_by) REFERENCES users(id)` |
| `major_incidents_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `major_incidents_reviewed_by_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (reviewed_by) REFERENCES users(id)` |
| `major_incidents_pkey` | 主キー |  | `PRIMARY KEY (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `major_incidents_declared_by_idx` |  |  | `btree (declared_by)` |
| `major_incidents_pkey` | 一意 | 制約 | `btree (request_id)` |
| `major_incidents_reviewed_by_idx` |  |  | `btree (reviewed_by)` |

### problem_records

論理名: 問題の記録 / 主題領域: 重大インシデント・問題・変更 / 作成したマイグレーション: `V66__create_problem_records.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `root_cause` | 根本原因 | `text` | NOT NULL |  |  |
| 3 | `workaround` | 回避策 | `text` | NOT NULL |  |  |
| 4 | `known_error` | 既知のエラー | `boolean` | NOT NULL |  |  |
| 5 | `fix_change_id` | 恒久対策の変更 | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `problem_records_known_error_has_workaround` | 検査 |  | `CHECK (((NOT known_error) OR (workaround <> ''::text)))` |
| `problem_records_fix_change_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (fix_change_id) REFERENCES service_requests(id) ON DELETE SET NULL (fix_change_id)` |
| `problem_records_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `problem_records_pkey` | 主キー |  | `PRIMARY KEY (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `problem_records_fix_change_id_idx` |  |  | `btree (fix_change_id)` |
| `problem_records_known_error_idx` |  |  | `btree (request_id) WHERE known_error` |
| `problem_records_pkey` | 一意 | 制約 | `btree (request_id)` |

### change_records

論理名: 変更の記録 / 主題領域: 重大インシデント・問題・変更 / 作成したマイグレーション: `V69__add_change_records.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `emergency` | 緊急 | `boolean` | NOT NULL |  |  |
| 3 | `rollback_plan` | 切り戻し計画 | `text` | NOT NULL |  |  |
| 4 | `result` | 結果 | `text` | NULL |  |  |
| 5 | `review_notes` | 振り返り | `text` | NOT NULL | `''::text` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `change_records_result_is_known` | 検査 |  | `CHECK ((result = ANY (ARRAY['SUCCESS'::text, 'PARTIAL'::text, 'FAILED'::text])))` |
| `change_records_review_notes_need_a_result` | 検査 |  | `CHECK (((result IS NOT NULL) OR (review_notes = ''::text)))` |
| `change_records_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `change_records_pkey` | 主キー |  | `PRIMARY KEY (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `change_records_pkey` | 一意 | 制約 | `btree (request_id)` |

## 影響するサービス

### request_services

論理名: 依頼の影響するサービス / 主題領域: 影響するサービス / 作成したマイグレーション: `V54__create_request_services.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_services_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_services_service_id_fkey` | 外部キー | [`services`](configuration.md#services) [configuration] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `request_services_pkey` | 主キー |  | `PRIMARY KEY (request_id, service_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_services_pkey` | 一意 | 制約 | `btree (request_id, service_id)` |
| `request_services_service_id_idx` |  |  | `btree (service_id)` |
