# ITSM (`itsm`)

重大インシデント・問題・変更として扱う依頼に付ける記録、依頼の影響するサービス、変更の凍結期間、顧客企業ごとのメンテナンスの時間帯。バックエンドの `itsm` グループの機能 (majorincident、problem、change、affectedservice、requestannouncement、maintenancewindow) が持つ。

前半の主題領域の節が論理設計 (実体・属性・関連) で、後半の「物理設計」の節が表・列・制約・索引。サービスデスク全体の方針とドメインの一覧は [DB の設計書](README.md) にある。

このファイルは `node scripts/check-db-docs.mjs --write` が生成する。手で編集しない。実体と属性の論理名と説明はマイグレーション `R__comments.sql` の `COMMENT ON` (`<論理名>: <説明>`)、ドメインと主題領域は `scripts/db-domains.json` に書く。

## 重大インシデント・問題・変更

依頼ごとに 1 件ずつ持つ、重大インシデントの振り返り、問題の調査結果、変更の切り戻し計画とレビュー。

```mermaid
erDiagram
    major_incidents["重大インシデント"]
    problem_records["問題の記録"]
    change_records["変更の記録"]
    service_requests["依頼 [servicedesk]"]
    users["利用者 [platform]"]
    service_requests ||--o| change_records : "依頼"
    users ||--o{ major_incidents : "宣言した人"
    service_requests ||--o| major_incidents : "依頼"
    users |o--o{ major_incidents : "振り返った人"
    service_requests ||--o| problem_records : "依頼"
```

### 重大インシデント (`major_incidents`)

重大インシデントと宣言した依頼と、その振り返り。振り返りの原因・対策・確認者・確認日時はすべて揃えて持つ。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| 宣言した人 | `declared_by` | |
| 宣言日時 | `declared_at` | |
| 原因 | `cause` | 振り返りの原因 |
| 対策 | `actions` | 振り返りの対策 |
| 振り返った人 | `reviewed_by` | |
| 振り返り日時 | `reviewed_at` | |

### 問題の記録 (`problem_records`)

問題の依頼について調べて分かったこと。依頼ごとに 1 件。既知のエラーには回避策が要る。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | 問題の依頼 |
| 根本原因 | `root_cause` | |
| 回避策 | `workaround` | 恒久対策までのあいだ使える手順 |
| 既知のエラー | `known_error` | 原因が分かり、回避策があるもの |

### 変更の記録 (`change_records`)

変更の依頼の種類、リスクと実施の時間帯、元へ戻す手順、実施後のレビュー。依頼ごとに 1 件。標準の変更かどうかはリクエストタイプで決まり、ここには持たない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | 変更の依頼 |
| 緊急 | `emergency` | 緊急の変更なら真、通常の変更なら偽。標準の変更では使わない |
| 切り戻し計画 | `rollback_plan` | うまくいかなかったときに元へ戻す手順。空なら未記入 |
| 結果 | `result` | 実施後のレビューの結果。`SUCCESS`・`PARTIAL`・`FAILED`。空ならまだレビューしていない |
| 振り返り | `review_notes` | 実施後のレビューの文章。結果が成功でないときは必須 (アプリが検査)。結果が空なら空 |
| リスク | `risk` | `LOW`・`MEDIUM`・`HIGH`。リスクと開始・終了の予定は組で持ち、空なら予定は未定 |
| 開始の予定 | `planned_start` | |
| 終了の予定 | `planned_end` | 開始より後で、開始から 30 日まで (30 日まではアプリが確かめる) |

## 影響するサービス

依頼が影響するサービス。

```mermaid
erDiagram
    request_services["依頼の影響するサービス"]
    service_requests["依頼 [servicedesk]"]
    services["サービス [platform]"]
    service_requests ||--o{ request_services : "依頼"
    services ||--o{ request_services : "サービス"
```

### 依頼の影響するサービス (`request_services`)

依頼 (主にインシデント) と、影響を受けるサービスの多対多の関連。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| サービス | `service_id` | |

## 依頼のお知らせ

障害や変更の依頼から作った、お客様へのお知らせ。

```mermaid
erDiagram
    request_announcements["依頼のお知らせ"]
    announcements["お知らせ [selfservice]"]
    service_requests["依頼 [servicedesk]"]
    announcements ||--o{ request_announcements : "お知らせ"
    service_requests ||--o{ request_announcements : "依頼"
```

### 依頼のお知らせ (`request_announcements`)

インシデントか変更の依頼と、そこから作ったお知らせの多対多の関連。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| お知らせ | `announcement_id` | |

## 変更の凍結期間

年末年始など、変更をしない期間。依頼とは結び付かず、変更の予定の時間帯と重なるかを画面で示す。

```mermaid
erDiagram
    change_freezes["変更の凍結期間"]
```

### 変更の凍結期間 (`change_freezes`)

管理者が決める、変更をしない期間。すべてのサービスに効く。重なる変更の予定に印を付けるだけで、予定の保存は止めない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 凍結期間 ID | `id` | |
| 名前 | `name` | 1〜100 文字。毎年同じ名前 (年末年始など) を使えるので一意にしない |
| 開始 | `starts_at` | |
| 終了 | `ends_at` | 開始より後で、開始から 92 日まで (92 日まではアプリが確かめる) |

## メンテナンスの時間帯

顧客企業ごとに、作業してよい曜日と時刻。変更の依頼の影響するサービスを契約している企業の時間帯と、変更の予定を比べる。

```mermaid
erDiagram
    maintenance_windows["メンテナンスの時間帯"]
    customer_companies["顧客企業 [platform]"]
    customer_companies ||--o{ maintenance_windows : "顧客企業"
```

### メンテナンスの時間帯 (`maintenance_windows`)

顧客企業で作業してよい、毎週の曜日と時刻 (東京の時刻)。1 つの企業に 14 個まで (アプリが確かめる)。行の無い企業は、いつでも作業してよいものとする。企業を消すと消える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 顧客企業 | `company_id` | |
| 曜日 | `day_of_week` | 時間帯が始まる曜日 (`MONDAY`〜`SUNDAY`) |
| 開始 | `starts_at` | 同じ企業・同じ曜日に、同じ開始の時間帯は 1 つだけ |
| 終了 | `ends_at` | 開始と同じにはできない。開始より前なら、翌日のその時刻まで |

## 物理設計

この節は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は前半の論理設計から取る。CI はマイグレーションとこの節が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](README.md) にある。

### 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`major_incidents`](#major_incidents) | 重大インシデント | 重大インシデント・問題・変更 | `V55__create_major_incidents.sql` |
| [`problem_records`](#problem_records) | 問題の記録 | 重大インシデント・問題・変更 | `V66__create_problem_records.sql` |
| [`change_records`](#change_records) | 変更の記録 | 重大インシデント・問題・変更 | `V69__add_change_records.sql` |
| [`request_services`](#request_services) | 依頼の影響するサービス | 影響するサービス | `V54__create_request_services.sql` |
| [`request_announcements`](#request_announcements) | 依頼のお知らせ | 依頼のお知らせ | `V116__add_request_announcements.sql` |
| [`change_freezes`](#change_freezes) | 変更の凍結期間 | 変更の凍結期間 | `V140__add_change_freezes.sql` |
| [`maintenance_windows`](#maintenance_windows) | メンテナンスの時間帯 | メンテナンスの時間帯 | `V141__add_maintenance_windows.sql` |

### 重大インシデント・問題・変更 の表

#### major_incidents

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

#### problem_records

論理名: 問題の記録 / 主題領域: 重大インシデント・問題・変更 / 作成したマイグレーション: `V66__create_problem_records.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `root_cause` | 根本原因 | `text` | NOT NULL |  |  |
| 3 | `workaround` | 回避策 | `text` | NOT NULL |  |  |
| 4 | `known_error` | 既知のエラー | `boolean` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `problem_records_known_error_has_workaround` | 検査 |  | `CHECK (((NOT known_error) OR (workaround <> ''::text)))` |
| `problem_records_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `problem_records_pkey` | 主キー |  | `PRIMARY KEY (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `problem_records_known_error_idx` |  |  | `btree (request_id) WHERE known_error` |
| `problem_records_pkey` | 一意 | 制約 | `btree (request_id)` |

#### change_records

論理名: 変更の記録 / 主題領域: 重大インシデント・問題・変更 / 作成したマイグレーション: `V69__add_change_records.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `emergency` | 緊急 | `boolean` | NOT NULL |  |  |
| 3 | `rollback_plan` | 切り戻し計画 | `text` | NOT NULL |  |  |
| 4 | `result` | 結果 | `text` | NULL |  |  |
| 5 | `review_notes` | 振り返り | `text` | NOT NULL | `''::text` |  |
| 6 | `risk` | リスク | `text` | NULL |  |  |
| 7 | `planned_start` | 開始の予定 | `timestamp with time zone` | NULL |  |  |
| 8 | `planned_end` | 終了の予定 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `change_records_ends_after_it_starts` | 検査 |  | `CHECK ((planned_end > planned_start))` |
| `change_records_plan_is_whole` | 検査 |  | `CHECK ((((risk IS NULL) = (planned_start IS NULL)) AND ((planned_start IS NULL) = (planned_end IS NULL))))` |
| `change_records_result_is_known` | 検査 |  | `CHECK ((result = ANY (ARRAY['SUCCESS'::text, 'PARTIAL'::text, 'FAILED'::text])))` |
| `change_records_review_notes_need_a_result` | 検査 |  | `CHECK (((result IS NOT NULL) OR (review_notes = ''::text)))` |
| `change_records_risk_is_known` | 検査 |  | `CHECK ((risk = ANY (ARRAY['LOW'::text, 'MEDIUM'::text, 'HIGH'::text])))` |
| `change_records_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `change_records_pkey` | 主キー |  | `PRIMARY KEY (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `change_records_pkey` | 一意 | 制約 | `btree (request_id)` |
| `change_records_planned_start` |  |  | `btree (planned_start) WHERE (planned_start IS NOT NULL)` |

### 影響するサービス の表

#### request_services

論理名: 依頼の影響するサービス / 主題領域: 影響するサービス / 作成したマイグレーション: `V54__create_request_services.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_services_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_services_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `request_services_pkey` | 主キー |  | `PRIMARY KEY (request_id, service_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_services_pkey` | 一意 | 制約 | `btree (request_id, service_id)` |
| `request_services_service_id_idx` |  |  | `btree (service_id)` |

### 依頼のお知らせ の表

#### request_announcements

論理名: 依頼のお知らせ / 主題領域: 依頼のお知らせ / 作成したマイグレーション: `V116__add_request_announcements.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `announcement_id` | お知らせ | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_announcements_announcement_id_fkey` | 外部キー | [`announcements`](selfservice.md#announcements) [selfservice] | `FOREIGN KEY (announcement_id) REFERENCES announcements(id) ON DELETE CASCADE` |
| `request_announcements_request_id_fkey` | 外部キー | [`service_requests`](servicedesk.md#service_requests) [servicedesk] | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_announcements_pkey` | 主キー |  | `PRIMARY KEY (request_id, announcement_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_announcements_announcement` |  |  | `btree (announcement_id)` |
| `request_announcements_pkey` | 一意 | 制約 | `btree (request_id, announcement_id)` |

### 変更の凍結期間 の表

#### change_freezes

論理名: 変更の凍結期間 / 主題領域: 変更の凍結期間 / 作成したマイグレーション: `V140__add_change_freezes.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 凍結期間 ID | `uuid` | NOT NULL |  | PK |
| 2 | `name` | 名前 | `text` | NOT NULL |  |  |
| 3 | `starts_at` | 開始 | `timestamp with time zone` | NOT NULL |  |  |
| 4 | `ends_at` | 終了 | `timestamp with time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `change_freezes_ends_after_start` | 検査 |  | `CHECK ((ends_at > starts_at))` |
| `change_freezes_name_fits` | 検査 |  | `CHECK (((char_length(name) >= 1) AND (char_length(name) <= 100)))` |
| `change_freezes_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `change_freezes_pkey` | 一意 | 制約 | `btree (id)` |

### メンテナンスの時間帯 の表

#### maintenance_windows

論理名: メンテナンスの時間帯 / 主題領域: メンテナンスの時間帯 / 作成したマイグレーション: `V141__add_maintenance_windows.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `company_id` | 顧客企業 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `day_of_week` | 曜日 | `text` | NOT NULL |  | PK |
| 3 | `starts_at` | 開始 | `time without time zone` | NOT NULL |  | PK |
| 4 | `ends_at` | 終了 | `time without time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `maintenance_windows_day_of_week_is_known` | 検査 |  | `CHECK ((day_of_week = ANY (ARRAY['MONDAY'::text, 'TUESDAY'::text, 'WEDNESDAY'::text, 'THURSDAY'::text, 'FRIDAY'::text, 'SATURDAY'::text, 'SUNDAY'::text])))` |
| `maintenance_windows_has_a_length` | 検査 |  | `CHECK ((ends_at <> starts_at))` |
| `maintenance_windows_company_id_fkey` | 外部キー | [`customer_companies`](platform.md#customer_companies) [platform] | `FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE` |
| `maintenance_windows_pkey` | 主キー |  | `PRIMARY KEY (company_id, day_of_week, starts_at)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `maintenance_windows_pkey` | 一意 | 制約 | `btree (company_id, day_of_week, starts_at)` |
