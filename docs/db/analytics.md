# 分析と監査 (`analytics`)

作業時間の記録、管理者の設定変更の監査ログ、顧客企業への月次の報告の送り先。バックエンドの `analytics` グループの機能 (worklog、audit、monthlyreport) が持つ。

前半の主題領域の節が論理設計 (実体・属性・関連) で、後半の「物理設計」の節が表・列・制約・索引。サービスデスク全体の方針とドメインの一覧は [DB の設計書](README.md) にある。

このファイルは `node scripts/check-db-docs.mjs --write` が生成する。手で編集しない。実体と属性の論理名と説明はマイグレーション `R__comments.sql` の `COMMENT ON` (`<論理名>: <説明>`)、ドメインと主題領域は `scripts/db-domains.json` に書く。

## 作業時間

エージェントが依頼に使った時間。

```mermaid
erDiagram
    work_logs["作業時間"]
    users["利用者 [platform]"]
    service_requests["依頼 [servicedesk]"]
    users ||--o{ work_logs : "記録した人"
    service_requests ||--o{ work_logs : "依頼"
```

### 作業時間 (`work_logs`)

エージェントが依頼に使った時間の記録。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 作業時間 ID | `id` | |
| 依頼 | `request_id` | |
| 記録した人 | `author_id` | |
| 分 | `minutes` | 1 日 (1440 分) まで |
| 作業日 | `worked_on` | |
| メモ | `note` | |

## 監査ログ

管理者の設定変更の記録。

```mermaid
erDiagram
    audit_entries["監査ログ"]
    users["利用者 [platform]"]
    users ||--o{ audit_entries : "操作した人"
```

### 監査ログ (`audit_entries`)

管理者が行った設定の変更 (利用者の招待、サービスやワークフローの変更など) の記録。消さない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 記録 ID | `id` | |
| 日時 | `occurred_at` | |
| 操作した人 | `actor_id` | |
| 操作 | `action` | `USER_INVITED`・`SERVICE_CREATED`・`WORKFLOW_CHANGED` など。一覧はバックエンドの `AuditAction` と同じ |
| 対象 | `subject` | 変更した対象の名前 (サービスのキーなど) |
| 変更内容 | `changes` | 項目ごとの変更前と変更後の値 |

## 月次の報告

顧客企業ごとに、前の月の顧客別のレポートをお客様へメールで送る設定。

```mermaid
erDiagram
    monthly_reports["月次の報告"]
    monthly_report_recipients["月次の報告の送り先"]
    users["利用者 [platform]"]
    customer_companies["顧客企業 [platform]"]
    monthly_reports ||--o{ monthly_report_recipients : "顧客企業"
    users ||--o{ monthly_report_recipients : "お客様"
    customer_companies ||--o| monthly_reports : "顧客企業"
```

### 月次の報告 (`monthly_reports`)

顧客企業ごとに、毎月いつ報告を送るかと、どの月まで送ったか。行が無い企業には送らない。企業を消すと消える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 顧客企業 | `company_id` | 1 つの企業に 1 行 |
| 送る日 | `send_day` | 毎月の 1〜28 日。この日 (東京の暦) になると前の月の報告を送る |
| 送った月 | `sent_through` | 送り終えた最後の月の 1 日。同じ月を二度送らないために使う。初めて設定したときは、送る日をすでに過ぎた月を送ったものとし、過去の月はさかのぼって送らない |

### 月次の報告の送り先 (`monthly_report_recipients`)

月次の報告を受け取るお客様。送るときに、その企業の組織に入っていて、ログインを止めていないお客様だけに送る (外れた人は画面にも出ない)。お客様のアカウントや企業の設定を消すと消える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 顧客企業 | `company_id` | |
| お客様 | `user_id` | |

## 物理設計

この節は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は前半の論理設計から取る。CI はマイグレーションとこの節が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](README.md) にある。

### 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`work_logs`](#work_logs) | 作業時間 | 作業時間 | `V45__create_work_logs.sql` |
| [`audit_entries`](#audit_entries) | 監査ログ | 監査ログ | `V31__create_audit_entries.sql` |
| [`monthly_reports`](#monthly_reports) | 月次の報告 | 月次の報告 | `V136__add_monthly_reports.sql` |
| [`monthly_report_recipients`](#monthly_report_recipients) | 月次の報告の送り先 | 月次の報告 | `V136__add_monthly_reports.sql` |

### 作業時間 の表

#### work_logs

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

### 監査ログ の表

#### audit_entries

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
| `audit_entries_action_is_known` | 検査 |  | `CHECK ((action = ANY (ARRAY['USER_INVITED'::text, 'ACCOUNT_CHANGED'::text, 'SIGN_UP_CHANGED'::text, 'ASSISTANT_CHANGED'::text, 'SERVICE_DESK_RENAMED'::text, 'BRAND_COLOR_CHANGED'::text, 'LOGO_CHANGED'::text, 'LOGO_REMOVED'::text, 'CUSTOMER_COMPANY_CREATED'::text, 'CUSTOMER_COMPANY_RENAMED'::text, 'CUSTOMER_COMPANY_DELETED'::text, 'DEPARTMENT_CREATED'::text, 'DEPARTMENT_CHANGED'::text, 'DEPARTMENT_DELETED'::text, 'DEPARTMENT_DOCUMENT_ADDED'::text, 'DEPARTMENT_DOCUMENT_DELETED'::text, 'ORGANIZATION_CREATED'::text, 'ORGANIZATION_RENAMED'::text, 'ORGANIZATION_DELETED'::text, 'ORGANIZATION_MOVED'::text, 'ORGANIZATION_MEMBER_ADDED'::text, 'ORGANIZATION_MEMBER_REMOVED'::text, 'SERVICE_CREATED'::text, 'SERVICE_DETAILS_CHANGED'::text, 'PORTAL_CHANGED'::text, 'CALENDAR_CHANGED'::text, 'REQUEST_TYPE_CREATED'::text, 'REQUEST_TYPE_CHANGED'::text, 'REQUEST_TYPE_DELETED'::text, 'EMAIL_CHANNEL_CHANGED'::text, 'EMAIL_CHANNEL_DELETED'::text, 'WEBHOOK_CREATED'::text, 'WEBHOOK_DELETED'::text, 'ON_CALL_CHANGED'::text, 'ON_CALL_DELETED'::text, 'ALERT_INTEGRATION_CREATED'::text, 'ALERT_INTEGRATION_DELETED'::text, 'ESCALATION_CHANGED'::text, 'TEAM_CREATED'::text, 'TEAM_CHANGED'::text, 'TEAM_DELETED'::text, 'STAFF_FIELDS_CHANGED'::text, 'SLA_METRICS_CHANGED'::text, 'WORKFLOW_CHANGED'::text, 'SLA_GOALS_CHANGED'::text, 'CUSTOMER_NOTICE_CHANGED'::text, 'CUSTOMER_NOTICE_RESET'::text, 'AUTOMATION_RULE_CREATED'::text, 'AUTOMATION_RULE_CHANGED'::text, 'AUTOMATION_RULE_DELETED'::text, 'ASSET_TYPE_CREATED'::text, 'ASSET_TYPE_CHANGED'::text, 'ASSET_TYPE_DELETED'::text, 'ANNOUNCEMENT_CREATED'::text, 'ANNOUNCEMENT_CHANGED'::text, 'ANNOUNCEMENT_DELETED'::text, 'ANNOUNCEMENT_NOTIFIED'::text, 'SERVICE_CHANGED'::text, 'CONTRACT_CREATED'::text, 'CONTRACT_CHANGED'::text, 'CONTRACT_DELETED'::text, 'PAST_REQUESTS_IMPORTED'::text, 'MONTHLY_REPORT_CHANGED'::text, 'CHANGE_FREEZE_ADDED'::text, 'CHANGE_FREEZE_REMOVED'::text, 'MAINTENANCE_WINDOWS_CHANGED'::text, 'RETENTION_CHANGED'::text, 'LEGAL_HOLD_PLACED'::text, 'LEGAL_HOLD_LIFTED'::text, 'DATA_PURGED'::text, 'VENDOR_ADDED'::text, 'VENDOR_CHANGED'::text, 'VENDOR_REMOVED'::text, 'RECURRING_WORK_ADDED'::text, 'RECURRING_WORK_CHANGED'::text, 'RECURRING_WORK_REMOVED'::text])))` |
| `audit_entries_actor_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (actor_id) REFERENCES users(id)` |
| `audit_entries_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `audit_entries_actor_id_idx` |  |  | `btree (actor_id)` |
| `audit_entries_pkey` | 一意 | 制約 | `btree (id)` |

### 月次の報告 の表

#### monthly_reports

論理名: 月次の報告 / 主題領域: 月次の報告 / 作成したマイグレーション: `V136__add_monthly_reports.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `company_id` | 顧客企業 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `send_day` | 送る日 | `smallint` | NOT NULL |  |  |
| 3 | `sent_through` | 送った月 | `date` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `monthly_reports_send_day_fits` | 検査 |  | `CHECK (((send_day >= 1) AND (send_day <= 28)))` |
| `monthly_reports_sent_through_is_a_month` | 検査 |  | `CHECK ((EXTRACT(day FROM sent_through) = (1)::numeric))` |
| `monthly_reports_company_id_fkey` | 外部キー | [`customer_companies`](platform.md#customer_companies) [platform] | `FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE` |
| `monthly_reports_pkey` | 主キー |  | `PRIMARY KEY (company_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `monthly_reports_pkey` | 一意 | 制約 | `btree (company_id)` |

#### monthly_report_recipients

論理名: 月次の報告の送り先 / 主題領域: 月次の報告 / 作成したマイグレーション: `V136__add_monthly_reports.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `company_id` | 顧客企業 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | お客様 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `monthly_report_recipients_company_id_fkey` | 外部キー | [`monthly_reports`](#monthly_reports) | `FOREIGN KEY (company_id) REFERENCES monthly_reports(company_id) ON DELETE CASCADE` |
| `monthly_report_recipients_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `monthly_report_recipients_pkey` | 主キー |  | `PRIMARY KEY (company_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `monthly_report_recipients_pkey` | 一意 | 制約 | `btree (company_id, user_id)` |
| `monthly_report_recipients_user` |  |  | `btree (user_id)` |
