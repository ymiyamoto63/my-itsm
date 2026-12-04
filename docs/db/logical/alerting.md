# 論理設計書: 当番とアラート

監視ツールからのアラートを受け、オンコールの当番に知らせ、応答がなければエスカレーションする。バックエンドの `alerting` グループの機能 (alert、oncall) が持つ。

表の型、制約、索引は [物理設計書](../physical/alerting.md) にある。サービスデスク全体の方針とドメインの一覧は [DB の設計書](../README.md) にある。

## アラート

監視の連携、アラート、エスカレーションの手順と進み具合。

```mermaid
erDiagram
    alert_integrations["アラートの連携"]
    alerts["アラート"]
    escalation_steps["エスカレーションの手順"]
    alert_escalations["アラートのエスカレーション"]
    service_projects["サービスプロジェクト [platform]"]
    users["利用者 [platform]"]
    service_requests["依頼 [servicedesk]"]
    alerts ||--o{ alert_escalations : "アラート"
    service_projects ||--o{ alert_integrations : "プロジェクト"
    users |o--o{ alerts : "確認した人"
    users |o--o{ alerts : "閉じた人"
    alert_integrations |o--o{ alerts : "連携"
    service_projects ||--o{ alerts : "プロジェクト"
    service_requests |o--o{ alerts : "依頼"
    users |o--o{ alerts : "対応者"
    service_projects ||--o{ escalation_steps : "プロジェクト"
    users |o--o{ escalation_steps : "利用者"
```

### アラートの連携 (`alert_integrations`)

監視ツールがアラートを送る窓口。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 連携 ID | `id` | |
| プロジェクト | `project_id` | |
| 名前 | `name` | |
| トークンのハッシュ | `token_hash` | 一意 |
| 作成日時 | `created_at` | |
| 最後に受け付けた日時 | `last_received_at` | |

### アラート (`alerts`)

監視ツールなどから届いた異常の知らせ。閉じていない同じ連携・同じ別名のアラートは 1 つにまとめ、発生回数を数える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| アラート ID | `id` | |
| プロジェクト | `project_id` | |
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

確認されないアラートを、時間が経つごとに誰に知らせるかの手順。プロジェクトごとに順番を持つ。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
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
    service_projects["サービスプロジェクト [platform]"]
    on_call_rotations ||--o{ on_call_members : "プロジェクト"
    users ||--o{ on_call_members : "メンバー"
    on_call_rotations ||--o{ on_call_overrides : "プロジェクト"
    users ||--o{ on_call_overrides : "代わりの当番"
    service_projects ||--o| on_call_rotations : "プロジェクト"
```

### オンコールのローテーション (`on_call_rotations`)

プロジェクトごとに 1 つ。メンバーが決まった日数ずつ順番に当番を務める。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
| 最初の交代日時 | `first_handoff` | プロジェクトのタイムゾーンでの日時 |
| 交代の日数 | `shift_days` | 1 から 28 |

### オンコールのメンバー (`on_call_members`)

ローテーションの当番の順番。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
| 順番 | `position` | 0 から |
| メンバー | `user_id` | ローテーションの中で一意 |

### オンコールの代わり (`on_call_overrides`)

決まった期間だけ当番を別の人に代える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 代わり ID | `id` | |
| プロジェクト | `project_id` | |
| 代わりの当番 | `user_id` | |
| 開始日時 | `starts_at` | |
| 終了日時 | `ends_at` | 開始より後 |
