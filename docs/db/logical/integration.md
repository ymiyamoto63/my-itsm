# 論理設計書: 自動化と連携

メールや Webhook による依頼の受付、お客様への通知、自動化のルール。バックエンドの `integration` グループの機能 (intake、notification、automation) が持つ。

表の型、制約、索引は [物理設計書](../physical/integration.md) にある。サービスデスク全体の方針とドメインの一覧は [DB の設計書](../README.md) にある。

## 受付チャネル

メールと Webhook で受け付けた記録。窓口の設定は [基盤](platform.md) にある。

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
    service_projects["サービスプロジェクト [platform]"]
    service_projects ||--o{ customer_notice_templates : "プロジェクト"
```

### お客様への通知のひな形 (`customer_notice_templates`)

依頼の受付・返信・ステータスの変更をお客様にメールで知らせるときの文面。行がない出来事は既定の文面を使う。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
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
    service_projects["サービスプロジェクト [platform]"]
    service_requests["依頼 [servicedesk]"]
    service_projects ||--o{ automation_rules : "プロジェクト"
    service_requests ||--o{ automation_runs : "依頼"
    automation_rules ||--o{ automation_runs : "ルール"
```

### 自動化のルール (`automation_rules`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| ルール ID | `id` | |
| プロジェクト | `project_id` | |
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
