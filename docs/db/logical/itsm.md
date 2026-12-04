# 論理設計書: ITSM

重大インシデント・問題・変更として扱う依頼に付ける記録と、依頼の影響するサービス。バックエンドの `itsm` グループの機能 (majorincident、problem、change、affectedservice) が持つ。

表の型、制約、索引は [物理設計書](../physical/itsm.md) にある。サービスデスク全体の方針とドメインの一覧は [DB の設計書](../README.md) にある。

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
    service_requests |o--o{ problem_records : "恒久対策の変更"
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
| 恒久対策の変更 | `fix_change_id` | 根本原因を取り除く、同じプロジェクトの変更の依頼。変更を消すと空になる |

### 変更の記録 (`change_records`)

変更の依頼の種類と、元へ戻す手順と、実施後のレビュー。依頼ごとに 1 件。標準の変更かどうかは依頼タイプで決まり、ここには持たない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | 変更の依頼 |
| 緊急 | `emergency` | 緊急の変更なら真、通常の変更なら偽。標準の変更では使わない |
| 切り戻し計画 | `rollback_plan` | うまくいかなかったときに元へ戻す手順。空なら未記入 |
| 結果 | `result` | 実施後のレビューの結果。`SUCCESS`・`PARTIAL`・`FAILED`。空ならまだレビューしていない |
| 振り返り | `review_notes` | 実施後のレビューの文章。結果が成功でないときは必須 (アプリが検査)。結果が空なら空 |

## 影響するサービス

依頼が影響するサービス。

```mermaid
erDiagram
    request_services["依頼の影響するサービス"]
    service_requests["依頼 [servicedesk]"]
    services["サービス [configuration]"]
    service_requests ||--o{ request_services : "依頼"
    services ||--o{ request_services : "サービス"
```

### 依頼の影響するサービス (`request_services`)

依頼 (主にインシデント) と、影響を受けるサービスの多対多の関連。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| サービス | `service_id` | |
