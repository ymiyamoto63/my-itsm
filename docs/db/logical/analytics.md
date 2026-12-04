# 論理設計書: 分析と監査

作業時間の記録と、管理者の設定変更の監査ログ。バックエンドの `analytics` グループの機能 (worklog、audit) が持つ。

表の型、制約、索引は [物理設計書](../physical/analytics.md) にある。サービスデスク全体の方針とドメインの一覧は [DB の設計書](../README.md) にある。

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

管理者が行った設定の変更 (利用者の招待、プロジェクトやワークフローの変更など) の記録。消さない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 記録 ID | `id` | |
| 日時 | `occurred_at` | |
| 操作した人 | `actor_id` | |
| 操作 | `action` | `USER_INVITED`・`PROJECT_CREATED`・`WORKFLOW_CHANGED` など。一覧はバックエンドの `AuditAction` と同じ |
| 対象 | `subject` | 変更した対象の名前 (プロジェクトのキーなど) |
| 変更内容 | `changes` | 項目ごとの変更前と変更後の値 |
