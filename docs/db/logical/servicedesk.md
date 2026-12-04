# 論理設計書: サービスデスク

お客様やエージェントが出した依頼と、その対応の記録。バックエンドの `servicedesk` グループの機能 (request、task、stafffield、triage、slametric など) が持つ。

表の型、制約、索引は [物理設計書](../physical/servicedesk.md) にある。サービスデスク全体の方針とドメインの一覧は [DB の設計書](../README.md) にある。

## 依頼

依頼と、その履歴・コメント・添付・関係者・ラベル・関連。

```mermaid
erDiagram
    service_requests["依頼"]
    request_activity["依頼の履歴"]
    activity_mentions["メンション"]
    attachments["添付ファイル"]
    request_participants["依頼の関係者"]
    request_labels["依頼のラベル"]
    request_links["依頼の関連"]
    users["利用者 [platform]"]
    service_projects["サービスプロジェクト [platform]"]
    request_types["依頼タイプ [platform]"]
    customer_companies["顧客企業 [platform]"]
    organizations["組織 [platform]"]
    workflow_statuses["ステータス [platform]"]
    teams["チーム [platform]"]
    request_activity ||--o{ activity_mentions : "コメント"
    users ||--o{ activity_mentions : "利用者"
    request_activity |o--o{ attachments : "コメント"
    service_requests |o--o{ attachments : "依頼"
    users ||--o{ attachments : "アップロードした人"
    users |o--o{ request_activity : "操作した人"
    users |o--o{ request_activity : "変更前の利用者"
    service_requests ||--o{ request_activity : "依頼"
    users |o--o{ request_activity : "変更後の利用者"
    service_requests ||--o{ request_labels : "依頼"
    service_requests ||--o{ request_links : "関連元の依頼"
    service_requests ||--o{ request_links : "関連先の依頼"
    service_requests ||--o{ request_participants : "依頼"
    users ||--o{ request_participants : "関係者"
    users |o--o{ service_requests : "担当者"
    service_requests |o--o{ service_requests : "原因の問題"
    service_projects ||--o{ service_requests : "プロジェクト"
    users ||--o{ service_requests : "報告者"
    request_types |o--o{ service_requests : "依頼タイプ"
    customer_companies |o--o{ service_requests : "共有先の顧客企業"
    organizations |o--o{ service_requests : "共有先の組織"
    workflow_statuses ||--o{ service_requests : "ステータス"
    teams |o--o{ service_requests : "担当チーム"
```

### 依頼 (`service_requests`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 ID | `id` | |
| プロジェクト | `project_id` | |
| 番号 | `number` | プロジェクトの中で一意の連番。キーと合わせて `SD-12` のように見せる |
| 依頼タイプ | `request_type_id` | 依頼タイプを消すと空になる |
| 依頼タイプ名 | `request_type_name` | 依頼を作ったときの依頼タイプの名前。依頼タイプを消しても残る |
| 要約 | `summary` | |
| 詳細 | `details` | |
| 回答 | `answers` | 依頼タイプのフィールドへの回答 (ラベルと値の組の配列) |
| 報告者 | `reporter_id` | 依頼を出したお客様。代理で作ったときも、お客様を報告者にする |
| 作成日時 | `created_at` | |
| 優先度 | `priority` | `HIGHEST`・`HIGH`・`MEDIUM`・`LOW`・`LOWEST` |
| 担当者 | `assignee_id` | 空なら未割り当て |
| 更新日時 | `updated_at` | |
| 共有先の組織 | `shared_with` | この組織のメンバーにも依頼を見せる。組織を消すと空になる |
| 共有先の顧客企業 | `shared_with_company` | この顧客企業のすべての組織のメンバーにも依頼を見せる。共有先の組織とどちらか一方だけ。企業を消すと空になる |
| ステータス | `status_id` | 同じプロジェクトのステータス |
| 作業の分類 | `work_category` | 依頼を作ったときの依頼タイプの分類 |
| 原因の問題 | `problem_id` | インシデントだけが持つ、原因として結び付けた問題の依頼 |
| 変更のリスク | `change_risk` | 変更だけが持つ。`LOW`・`MEDIUM`・`HIGH` |
| 変更の開始予定 | `planned_start` | リスクと開始・終了予定は組で持つ |
| 変更の終了予定 | `planned_end` | 開始予定より後 |
| 担当チーム | `team_id` | チームを消すと空になる |

### 依頼の履歴 (`request_activity`)

依頼に起きたこと (ステータス・担当者・優先度などの変更、コメント、承認の決定) を時刻順に記録する。操作した人か、自動化のルールのどちらか一方を必ず持つ。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 履歴 ID | `id` | |
| 依頼 | `request_id` | |
| 操作した人 | `actor_id` | 自動化のルールが操作したときは空 |
| 種類 | `kind` | `STATUS_CHANGED`・`ASSIGNEE_CHANGED`・`PRIORITY_CHANGED`・`COMMENTED`・`APPROVAL_DECIDED`・`PROBLEM_LINKED`・`CHANGE_PLANNED`・`LABELS_CHANGED`・`TEAM_CHANGED` |
| 変更前の値 | `from_value` | 優先度やラベルなど、値で表せる変更の前の値 |
| 変更後の値 | `to_value` | 承認の決定では `APPROVED` か `DECLINED`、変更の計画ではリスク |
| 本文 | `body` | コメントだけが持つ。削除したコメントは空文字 |
| 社内メモ | `internal` | エージェントだけが見るコメント。コメントだけが真になれる |
| 日時 | `created_at` | |
| 変更前の利用者 | `from_user_id` | 担当者の変更の前の担当者 |
| 変更後の利用者 | `to_user_id` | 担当者の変更の後の担当者 |
| 変更前の名前 | `from_name` | ステータスやチームの変更の前の名前。名前を変えても記録は変わらない |
| 変更後の名前 | `to_name` | |
| 自動化のルール名 | `rule_name` | 自動化のルールが操作したときのルールの名前 |
| 編集日時 | `edited_at` | コメントを編集した日時 |
| 削除済み | `deleted` | コメントを削除したか |

### メンション (`activity_mentions`)

コメントの中で `@` で名前を挙げた利用者。挙げられた人に通知する。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| コメント | `activity_id` | |
| 利用者 | `user_id` | |

### 添付ファイル (`attachments`)

依頼かコメントに付けたファイル。アップロードした直後はどちらにも結び付かず、依頼やコメントを保存したときに結び付く。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 添付ファイル ID | `id` | アプリが採番する |
| アップロードした人 | `uploader_id` | |
| コメント | `activity_id` | コメントに付けたとき |
| ファイル名 | `file_name` | |
| 種類 | `content_type` | MIME タイプ |
| 大きさ | `size_bytes` | バイト数。内容の長さと一致する |
| 内容 | `content` | |
| アップロード日時 | `uploaded_at` | |
| 依頼 | `request_id` | 依頼を出すときに付けたとき。コメントと同時には持たない |

### 依頼の関係者 (`request_participants`)

報告者のほかに依頼を見て返信できるお客様。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| 関係者 | `user_id` | |
| 追加日時 | `added_at` | |

### 依頼のラベル (`request_labels`)

エージェントが依頼に付ける自由な分類。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| ラベル | `label` | 空白を含まない 50 文字までの文字列 |

### 依頼の関連 (`request_links`)

2 つの依頼の関係。向きを持つ。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 関連 ID | `id` | |
| 関連元の依頼 | `from_id` | |
| 関連先の依頼 | `to_id` | 関連元と異なる。同じ組は 1 度だけ |
| 種類 | `kind` | `RELATES` (関連する)・`DUPLICATES` (重複する)・`BLOCKS` (妨げる) |
| 作成日時 | `created_at` | |

## 承認

承認が必要なステータスに入った依頼の、承認の進み具合。承認者が承認か却下を決めると次のステータスへ進む。

```mermaid
erDiagram
    request_approvals["依頼の承認"]
    request_approval_approvers["依頼の承認者"]
    users["利用者 [platform]"]
    workflow_statuses["ステータス [platform]"]
    service_requests["依頼"]
    request_approvals ||--o{ request_approval_approvers : "承認"
    users ||--o{ request_approval_approvers : "承認者"
    workflow_statuses ||--o{ request_approvals : "承認したときのステータス"
    workflow_statuses ||--o{ request_approvals : "却下したときのステータス"
    service_requests ||--o| request_approvals : "依頼"
    workflow_statuses ||--o{ request_approvals : "承認を待つステータス"
```

### 依頼の承認 (`request_approvals`)

依頼が承認の必要なステータスに入ったときに作る、決定待ちの承認。依頼ごとに 1 件まで。必要な数だけ承認されるか、誰か 1 人が却下すると消え、結果は依頼の履歴に残る。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 承認 ID | `id` | |
| 依頼 | `request_id` | 一意 |
| 承認を待つステータス | `status_id` | |
| 承認したときのステータス | `approved_status_id` | 承認を作ったときのワークフローの設定を写す |
| 却下したときのステータス | `declined_status_id` | |
| 必要な承認の数 | `approvals_needed` | 承認を作ったときのワークフローの設定を写す |
| 作成日時 | `created_at` | |

### 依頼の承認者 (`request_approval_approvers`)

その承認を決められる利用者。承認を作ったときのステータスの承認者を写す。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 承認 | `approval_id` | |
| 承認者 | `user_id` | |
| 承認日時 | `approved_at` | この承認者が承認した日時。まだなら空 |

## エージェント用フィールドとタスク

エージェントだけが見る項目、依頼タイプごとのタスクのひな形と依頼のタスク、影響度と緊急度。

```mermaid
erDiagram
    staff_fields["エージェント用フィールド"]
    staff_field_values["エージェント用フィールドの値"]
    request_type_tasks["依頼タイプのタスクのひな形"]
    request_tasks["依頼のタスク"]
    request_assessments["依頼の影響度と緊急度"]
    service_requests["依頼"]
    users["利用者 [platform]"]
    teams["チーム [platform]"]
    request_types["依頼タイプ [platform]"]
    service_projects["サービスプロジェクト [platform]"]
    service_requests ||--o| request_assessments : "依頼"
    users |o--o{ request_tasks : "担当者"
    users |o--o{ request_tasks : "作った人"
    service_requests ||--o{ request_tasks : "依頼"
    teams |o--o{ request_tasks : "チーム"
    request_types ||--o{ request_type_tasks : "依頼タイプ"
    teams |o--o{ request_type_tasks : "チーム"
    staff_fields ||--o{ staff_field_values : "フィールド"
    service_requests ||--o{ staff_field_values : "依頼"
    service_projects ||--o{ staff_fields : "プロジェクト"
```

### エージェント用フィールド (`staff_fields`)

エージェントだけが見て入力する、プロジェクトごとの項目。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| フィールド ID | `id` | |
| プロジェクト | `project_id` | |
| ラベル | `label` | プロジェクトの中で一意 |
| 種類 | `kind` | 依頼タイプのフィールドと同じ種類 |
| 選択肢 | `options` | |
| 表示順 | `position` | |

### エージェント用フィールドの値 (`staff_field_values`)

依頼ごとのエージェント用フィールドの値。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| フィールド | `field_id` | |
| 値 | `value` | フィールドの種類に応じた文字列 |

### 依頼タイプのタスクのひな形 (`request_type_tasks`)

依頼タイプの依頼が作られたときに、自動で作る依頼のタスク。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| ひな形 ID | `id` | |
| 依頼タイプ | `request_type_id` | 依頼タイプを消すと一緒に消える |
| 表示順 | `position` | 依頼タイプの中で一意。この順にタスクを作る |
| タイトル | `title` | 200 文字まで |
| チーム | `team_id` | 依頼タイプと同じプロジェクトのチーム。チームを消すと空になる |

### 依頼のタスク (`request_tasks`)

1 件の依頼の作業を分けたもの (サブタスク)。チームと担当者に任せ、状態を進める。スタッフだけが見る。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| タスク ID | `id` | |
| 依頼 | `request_id` | |
| タイトル | `title` | 200 文字まで |
| チーム | `team_id` | 依頼と同じプロジェクトのチーム。チームを消すと空になる |
| 担当者 | `assignee_id` | 依頼を扱えるエージェントか管理者 |
| 状態 | `status` | 未着手 (`TODO`)・作業中 (`IN_PROGRESS`)・完了 (`DONE`) |
| 作った人 | `created_by` | タスクのひな形から作ったタスクは空 |
| 作成日時 | `created_at` | |
| 完了日時 | `completed_at` | 完了にした日時。完了でなければ空 |

### 依頼の影響度と緊急度 (`request_assessments`)

エージェントが依頼に付けた影響度と緊急度。依頼ごとに 1 件。組から依頼の優先度を決める。スタッフだけが見る。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| 影響度 | `impact` | 高 (`HIGH`)・中 (`MEDIUM`)・低 (`LOW`) |
| 緊急度 | `urgency` | 高 (`HIGH`)・中 (`MEDIUM`)・低 (`LOW`) |

## SLA

SLA の目標は、プロジェクトの既定・依頼タイプごと・独自の指標の 3 つで持つ。時間は [基盤](platform.md) の営業時間だけを数える。

```mermaid
erDiagram
    project_sla_goals["プロジェクトの SLA 目標"]
    request_type_sla_goals["依頼タイプの SLA 目標"]
    sla_metrics["SLA の指標"]
    sla_metric_goals["SLA の指標の目標"]
    service_projects["サービスプロジェクト [platform]"]
    request_types["依頼タイプ [platform]"]
    service_projects ||--o{ project_sla_goals : "プロジェクト"
    request_types ||--o{ request_type_sla_goals : "依頼タイプ"
    sla_metrics ||--o{ sla_metric_goals : "指標"
    service_projects ||--o{ sla_metrics : "プロジェクト"
```

### プロジェクトの SLA 目標 (`project_sla_goals`)

初回応答と解決までの時間の、優先度ごとの既定の目標。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
| 指標 | `metric` | `FIRST_RESPONSE` (初回応答) か `RESOLUTION` (解決) |
| 優先度 | `priority` | |
| 目標の分 | `target_minutes` | 営業時間で数える。1 から 60000 |

### 依頼タイプの SLA 目標 (`request_type_sla_goals`)

依頼タイプごとに、プロジェクトの既定を上書きする目標。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼タイプ | `request_type_id` | |
| 指標 | `metric` | |
| 優先度 | `priority` | |
| 目標の分 | `target_minutes` | |

### SLA の指標 (`sla_metrics`)

管理者が定義する独自の SLA。いつ数え始め、いつ止め、どのステータス分類の間は止めておくかを決める。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 指標 ID | `id` | |
| プロジェクト | `project_id` | |
| 名前 | `name` | プロジェクトの中で一意 |
| 開始の条件 | `starts_on` | `REQUEST_CREATED` (依頼の作成) か `WORK_STARTED` (対応の開始) |
| 停止の条件 | `stops_on` | `FIRST_REPLY` (最初の返信)・`WORK_STARTED`・`RESOLVED` (解決) |
| 一時停止するステータス分類 | `paused_in` | この分類のステータスにいる間は数えない |
| 表示順 | `position` | |

### SLA の指標の目標 (`sla_metric_goals`)

独自の SLA の、優先度ごとの目標。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 指標 | `metric_id` | |
| 優先度 | `priority` | |
| 目標の分 | `target_minutes` | |

## 依頼とほかの情報の結び付き

依頼に結び付けた資産、依頼から作った記事、依頼を受け付けたサービス。結び付きは依頼の側が持つ。

```mermaid
erDiagram
    request_assets["依頼の資産"]
    request_articles["依頼から作った記事"]
    request_intake_services["依頼の受け付けたサービス"]
    articles["記事 [selfservice]"]
    service_requests["依頼"]
    assets["資産 [configuration]"]
    services["サービス [configuration]"]
    articles ||--o| request_articles : "記事"
    service_requests ||--o{ request_articles : "依頼"
    assets ||--o{ request_assets : "資産"
    service_requests ||--o{ request_assets : "依頼"
    service_requests ||--o| request_intake_services : "依頼"
    services ||--o{ request_intake_services : "サービス"
```

### 依頼の資産 (`request_assets`)

依頼と資産の多対多の関連。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| 資産 | `asset_id` | |

### 依頼から作った記事 (`request_articles`)

解決した依頼から作った記事と、元の依頼の結び付き。記事ごとに 1 件。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 記事 | `article_id` | |
| 依頼 | `request_id` | 1 件の依頼から 10 件まで |

### 依頼の受け付けたサービス (`request_intake_services`)

依頼を作ったときに、依頼タイプの受け付けるサービスだったもの。あとで依頼タイプのサービスを変えても変わらない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | 依頼を消すと消える |
| サービス | `service_id` | サービスを消すと消える |

## 対応の支援

エージェントの返信の定型文、キューの保存フィルター、お客様の満足度の評価。

```mermaid
erDiagram
    reply_templates["返信の定型文"]
    saved_queue_filters["保存フィルター"]
    satisfaction_ratings["満足度の評価"]
    service_projects["サービスプロジェクト [platform]"]
    service_requests["依頼"]
    users["利用者 [platform]"]
    service_projects ||--o{ reply_templates : "プロジェクト"
    service_requests ||--o| satisfaction_ratings : "依頼"
    users ||--o{ saved_queue_filters : "持ち主"
```

### 返信の定型文 (`reply_templates`)

エージェントがコメントに差し込む定型文。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 定型文 ID | `id` | |
| プロジェクト | `project_id` | |
| 名前 | `name` | プロジェクトの中で一意 |
| 本文 | `body` | |

### 保存フィルター (`saved_queue_filters`)

エージェントがキューの絞り込み条件に名前を付けて保存したもの。共有すると、ほかのエージェントも使える。配列の条件は、空なら絞り込まない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| フィルター ID | `id` | |
| 持ち主 | `owner_id` | |
| 名前 | `name` | 持ち主の中で一意 |
| 共有 | `shared` | |
| プロジェクトのキー | `project_keys` | |
| 依頼タイプ | `request_type_ids` | |
| ステータス分類 | `statuses` | |
| 優先度 | `priorities` | |
| 自分が担当 | `assignee_me` | |
| 未割り当て | `assignee_unassigned` | |
| 担当者 | `assignee_ids` | |
| SLA | `sla` | `ANY` (問わない)・`AT_RISK` (期限が近い)・`BREACHED` (超過) |
| 作業の分類 | `work_categories` | |
| 検索文字列 | `search_text` | 要約や詳細に含む文字列 |
| ラベル | `labels` | |
| 報告者の文字列 | `reporter_text` | 報告者の名前・メールアドレス・組織の名前に含む文字列 |
| 作成からの日数 | `created_within_days` | この日数の間に作った依頼 (1 から 365) |
| 更新のない日数 | `not_updated_for_days` | この日数より長く更新のない依頼 (1 から 365) |
| 並び順 | `queue_order` | `RECENTLY_UPDATED`・`LEAST_RECENTLY_UPDATED`・`NEWEST`・`OLDEST`・`PRIORITY`・`ORGANIZATION` (報告者の組織の名前順) |
| チーム | `team_ids` | |
| 報告者の組織 | `organization_ids` | 報告者がどれかに入っている組織 |

### 満足度の評価 (`satisfaction_ratings`)

解決した依頼にお客様が付ける評価。依頼ごとに 1 件。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| 評価 | `rating` | 1 から 5 |
| コメント | `comment` | |
| 評価日時 | `rated_at` | |
