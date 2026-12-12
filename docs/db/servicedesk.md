# サービスデスク (`servicedesk`)

お客様やエージェントが出した依頼と、その対応の記録。バックエンドの `servicedesk` グループの機能 (request、task、stafffield、triage、sla など) が持つ。

前半の主題領域の節が論理設計 (実体・属性・関連) で、後半の「物理設計」の節が表・列・制約・索引。サービスデスク全体の方針とドメインの一覧は [DB の設計書](README.md) にある。

このファイルは `node scripts/check-db-docs.mjs --write` が生成する。手で編集しない。実体と属性の論理名と説明はマイグレーション `R__comments.sql` の `COMMENT ON` (`<論理名>: <説明>`)、ドメインと主題領域は `scripts/db-domains.json` に書く。

## 依頼

依頼と、その履歴・コメント・添付・関係者・ラベル・関連・元の番号。

```mermaid
erDiagram
    service_requests["依頼"]
    request_activity["依頼の履歴"]
    activity_mentions["メンション"]
    attachments["添付ファイル"]
    request_participants["依頼の関係者"]
    request_mail_copies["依頼のメールの共有先"]
    request_labels["依頼のラベル"]
    request_links["依頼の関連"]
    request_key_aliases["依頼の元の番号"]
    users["利用者 [platform]"]
    services["サービス [platform]"]
    contracts["契約 [configuration]"]
    service_plans["プラン [configuration]"]
    request_types["リクエストタイプ [platform]"]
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
    users |o--o{ request_activity : "承認・却下した人"
    users |o--o{ request_activity : "変更後の利用者"
    service_requests ||--o{ request_key_aliases : "依頼"
    services ||--o{ request_key_aliases : "サービス"
    service_requests ||--o{ request_labels : "依頼"
    service_requests ||--o{ request_links : "関連元の依頼"
    service_requests ||--o{ request_links : "関連先の依頼"
    service_requests ||--o{ request_mail_copies : "依頼"
    service_requests ||--o{ request_participants : "依頼"
    users ||--o{ request_participants : "関係者"
    users |o--o{ service_requests : "担当者"
    contracts |o--o{ service_requests : "適用した契約"
    service_plans |o--o{ service_requests : "SLA のプラン"
    users ||--o{ service_requests : "報告者"
    request_types |o--o{ service_requests : "リクエストタイプ"
    services ||--o{ service_requests : "サービス"
    customer_companies |o--o{ service_requests : "共有先の顧客企業"
    organizations |o--o{ service_requests : "共有先の組織"
    workflow_statuses ||--o{ service_requests : "ステータス"
    teams |o--o{ service_requests : "担当チーム"
```

### 依頼 (`service_requests`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 ID | `id` | |
| サービス | `service_id` | |
| 番号 | `number` | サービスの中で一意の連番。キーと合わせて `SD-12` のように見せる |
| リクエストタイプ | `request_type_id` | リクエストタイプを消すと空になる |
| リクエストタイプ名 | `request_type_name` | 依頼を作ったときのリクエストタイプの名前。リクエストタイプを消しても残る |
| 件名 | `summary` | |
| 詳細 | `details` | |
| 回答 | `answers` | リクエストタイプのフィールドへの回答 (ラベルと値の組の配列) |
| 報告者 | `reporter_id` | 依頼を出したお客様。代理で作ったときも、お客様を報告者にする |
| 作成日時 | `created_at` | |
| 優先度 | `priority` | `HIGHEST`・`HIGH`・`MEDIUM`・`LOW`・`LOWEST` |
| 担当者 | `assignee_id` | 空なら未割り当て |
| 更新日時 | `updated_at` | |
| 共有先の組織 | `shared_with` | この組織のメンバーにも依頼を見せる。組織を消すと空になる |
| ステータス | `status_id` | 同じサービスのステータス |
| 作業の分類 | `work_category` | 依頼を作ったときのリクエストタイプの分類 |
| 変更のリスク | `change_risk` | 変更だけが持つ。`LOW`・`MEDIUM`・`HIGH` |
| 変更の開始予定 | `planned_start` | リスクと開始・終了予定は組で持つ |
| 変更の終了予定 | `planned_end` | 開始予定より後 |
| 担当チーム | `team_id` | チームを消すと空になる |
| 共有先の顧客企業 | `shared_with_company` | この顧客企業のすべての組織のメンバーにも依頼を見せる。共有先の組織とどちらか一方だけ。企業を消すと空になる |
| SLA のプラン | `plan_id` | 依頼を作ったときに、報告者に効いていた契約のうち、いちばん上位のプラン。あとで契約を変えても変わらない。プランを消すと空になる |
| 適用した契約 | `contract_id` | 依頼を作ったときに、報告者に効いていた契約のうち、いちばん上位のプランの契約。このアプリのサービスへの依頼や、契約が無ければ空。契約を消すと空になる |
| 元の番号 | `original_key` | 前のシステムから取り込んだ問い合わせだけが持つ、前のシステムでの番号 (100 文字まで)。サービスの中で重ねない。持つ依頼は記録として扱い、報告者は移行用のアカウント、ステータスは完了の分類で、変えられない |
| 元の報告者 | `original_reporter` | 取り込んだ問い合わせの、前のシステムでの報告者の名前 (255 文字まで)。アカウントとは結び付けない。空でもよい |
| 元の顧客 | `original_customer` | 取り込んだ問い合わせの、前のシステムでの顧客の名前 (255 文字まで)。顧客企業とは結び付けない。空でもよい |
| 元の担当者 | `original_assignee` | 取り込んだ問い合わせの、前のシステムでの担当者の名前 (255 文字まで)。アカウントとは結び付けない。空でもよい |

### 依頼の履歴 (`request_activity`)

依頼に起きたこと (ステータス・担当者・優先度などの変更、コメント、承認の決定) を時刻順に記録する。操作した人か、自動化のルールのどちらか一方を必ず持つ。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 履歴 ID | `id` | |
| 依頼 | `request_id` | |
| 操作した人 | `actor_id` | 自動化のルールが操作したときは空 |
| 種類 | `kind` | `STATUS_CHANGED`・`ASSIGNEE_CHANGED`・`PRIORITY_CHANGED`・`COMMENTED`・`APPROVAL_DECIDED`・`CHANGE_PLANNED`・`LABELS_CHANGED`・`TEAM_CHANGED`・`MOVED` |
| 変更前の値 | `from_value` | 優先度やラベルなど、値で表せる変更の前の値。ほかのサービスへ移したときは元の番号 |
| 変更後の値 | `to_value` | 承認の決定では `APPROVED` か `DECLINED`、変更の計画ではリスク |
| 本文 | `body` | コメントだけが持つ。削除したコメントは空文字 |
| 社内メモ | `internal` | エージェントだけが見るコメント。コメントだけが真になれる |
| 日時 | `created_at` | |
| 変更前の利用者 | `from_user_id` | 担当者の変更の前の担当者 |
| 変更後の利用者 | `to_user_id` | 担当者の変更の後の担当者 |
| 変更前の名前 | `from_name` | ステータスやチームの変更の前の名前と、移す前のサービスの名前。名前を変えても記録は変わらない |
| 変更後の名前 | `to_name` | |
| 自動化のルール名 | `rule_name` | 自動化のルールが操作したときのルールの名前 |
| 編集日時 | `edited_at` | コメントを編集した日時 |
| 削除済み | `deleted` | コメントを削除したか |
| 回答の承認 | `reply_review` | 承認が要る回答だけが持つ。`PENDING` (承認待ち)・`APPROVED` (承認済み)・`DECLINED` (却下)。承認済みになるまでお客様には見えない |
| 承認・却下した人 | `reviewer_id` | 承認か却下を決めた人。承認待ちのあいだは空 |
| 却下の理由 | `decline_reason` | 却下したときだけ持つ |
| メールの共有先 | `mail_copy` | 依頼のメールの共有先が返信したときのアドレス。作者 (人・ルール・共有先) はどれか 1 つだけ |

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

### 依頼のメールの共有先 (`request_mail_copies`)

アカウントの無い人に、お客様に見える返信とステータスの変更をメールで送るアドレス。報告者と同じ顧客企業のお客様と同じドメインのものだけ。依頼ごとに 20 件まで。依頼を消すと消える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| メールアドレス | `email` | 小文字。アカウントのあるアドレスは入れない (参加者にする) |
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
| 種類 | `kind` | `RELATES` (関連する)・`DUPLICATES` (重複する)・`BLOCKS` (妨げる)・`CAUSED_BY` (インシデントの原因の問題。インシデントごとに 1 つ)・`FIXED_BY` (問題の恒久対策の変更。問題ごとに 1 つ)。作業の種類が合わなくなる移動をすると外れる |
| 作成日時 | `created_at` | |

### 依頼の元の番号 (`request_key_aliases`)

ほかのサービスへ移した依頼の、移す前の番号 (サービスと連番)。元の番号で開いた画面や、元の番号への返信のメールを、移した先の依頼に届ける。番号は使い回さない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| サービス | `service_id` | 移す前のサービス |
| 連番 | `number` | 移す前の連番。正の数 |
| 依頼 | `request_id` | 今の依頼。依頼を消すと一緒に消える |

## 承認

承認が必要なステータスに入った依頼の、承認の進み具合。承認者が承認か却下を決めると次のステータスへ進む。

```mermaid
erDiagram
    request_approvals["依頼の承認"]
    request_approval_approvers["依頼の承認者"]
    approval_delegations["承認の代理"]
    users["利用者 [platform]"]
    workflow_statuses["ステータス [platform]"]
    service_requests["依頼"]
    users ||--o{ approval_delegations : "代理"
    users ||--o| approval_delegations : "承認者"
    request_approvals ||--o{ request_approval_approvers : "承認"
    users |o--o{ request_approval_approvers : "承認した人"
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
| 作成日時 | `created_at` | |
| 必要な承認の数 | `approvals_needed` | 承認を作ったときのワークフローの設定を写す |

### 依頼の承認者 (`request_approval_approvers`)

その承認を決められる利用者。承認を作ったときのステータスの承認者を写す。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 承認 | `approval_id` | |
| 承認者 | `user_id` | |
| 承認日時 | `approved_at` | この承認者が承認した日時。まだなら空 |
| 承認した人 | `decided_by` | この承認者の分を承認した人。本人か、代理の人。承認日時と同時に入る |

### 承認の代理 (`approval_delegations`)

不在のスタッフが、自分が承認者の依頼の承認を任せたほかのスタッフ。設定がある間、代理の人は承認者の代わりに 1 回だけ承認か却下ができる (承認は承認者の分として数える)。期間は持たず、本人が解除するまで続く。代理の代理はたどらない。1 人が決められるのは 1 つの承認で 1 回だけで、自分が承認者の依頼では代理として決めない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 承認者 | `user_id` | 承認を任せるスタッフ。1 人に 1 つ。利用者を消すと一緒に消える |
| 代理 | `delegate_id` | 任されたスタッフ。承認者と異なる。利用者を消すと一緒に消える |

## スタッフ用の項目とタスク

エージェントだけが見る項目、リクエストタイプごとのタスクのテンプレートと依頼のタスク、影響度と緊急度。

```mermaid
erDiagram
    staff_fields["スタッフ用の項目"]
    staff_field_values["スタッフ用の項目の値"]
    request_type_tasks["リクエストタイプのタスクのテンプレート"]
    request_tasks["依頼のタスク"]
    request_assessments["依頼の影響度と緊急度"]
    service_requests["依頼"]
    users["利用者 [platform]"]
    teams["チーム [platform]"]
    request_types["リクエストタイプ [platform]"]
    services["サービス [platform]"]
    service_requests ||--o| request_assessments : "依頼"
    users |o--o{ request_tasks : "担当者"
    users |o--o{ request_tasks : "作った人"
    service_requests ||--o{ request_tasks : "依頼"
    teams |o--o{ request_tasks : "チーム"
    request_types ||--o{ request_type_tasks : "リクエストタイプ"
    teams |o--o{ request_type_tasks : "チーム"
    staff_fields ||--o{ staff_field_values : "フィールド"
    service_requests ||--o{ staff_field_values : "依頼"
    services ||--o{ staff_fields : "サービス"
```

### スタッフ用の項目 (`staff_fields`)

エージェントだけが見て入力する、サービスごとの項目。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| フィールド ID | `id` | |
| サービス | `service_id` | |
| ラベル | `label` | サービスの中で一意 |
| 種類 | `kind` | リクエストタイプのフィールドと同じ種類 |
| 選択肢 | `options` | |
| 表示順 | `position` | |

### スタッフ用の項目の値 (`staff_field_values`)

依頼ごとのスタッフ用の項目の値。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| フィールド | `field_id` | |
| 値 | `value` | フィールドの種類に応じた文字列 |

### リクエストタイプのタスクのテンプレート (`request_type_tasks`)

リクエストタイプの依頼が作られたときに、自動で作る依頼のタスク。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| テンプレート ID | `id` | |
| リクエストタイプ | `request_type_id` | リクエストタイプを消すと一緒に消える |
| 表示順 | `position` | リクエストタイプの中で一意。この順にタスクを作る |
| タイトル | `title` | 200 文字まで |
| チーム | `team_id` | リクエストタイプのサービスの主管部のチーム。チームを消すと空になる |

### 依頼のタスク (`request_tasks`)

1 件の依頼の作業を分けたもの (サブタスク)。チームと担当者に任せ、状態を進める。スタッフだけが見る。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| タスク ID | `id` | |
| 依頼 | `request_id` | |
| タイトル | `title` | 200 文字まで |
| チーム | `team_id` | 依頼のサービスの主管部のチーム。チームを消すと空になる |
| 担当者 | `assignee_id` | 依頼を扱えるエージェントか管理者 |
| 状態 | `status` | 未着手 (`TODO`)・作業中 (`IN_PROGRESS`)・完了 (`DONE`) |
| 作った人 | `created_by` | タスクのテンプレートから作ったタスクは空 |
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

SLA は、サービスごとの指標で測る。指標は、何の時間を測るか (測り始め・止めておくステータス分類・測り終わり) と、優先度ごとの目標を持つ。新しいサービスには初回応答と解決の指標を作る。目標はリクエストタイプごと・サービスのプランごとに上書きでき、依頼にはプラン > リクエストタイプ > サービスの順に、指標と優先度の組ごとに効く。時間は [基盤](platform.md) の営業時間だけを数える。ただし、24 時間 365 日で測るプランの依頼は、すべての時間を数える。

```mermaid
erDiagram
    sla_metrics["SLA の指標"]
    sla_metric_goals["SLA の指標の目標"]
    request_type_sla_goals["リクエストタイプの SLA 目標"]
    plan_sla_calendars["プランの SLA を測る時間"]
    plan_sla_goals["プランの SLA 目標"]
    request_sla_results["依頼の SLA の結果"]
    service_plans["プラン [configuration]"]
    service_requests["依頼"]
    request_types["リクエストタイプ [platform]"]
    services["サービス [platform]"]
    service_plans ||--o| plan_sla_calendars : "プラン"
    sla_metrics ||--o{ plan_sla_goals : "指標"
    service_plans ||--o{ plan_sla_goals : "プラン"
    service_requests ||--o{ request_sla_results : "依頼"
    sla_metrics ||--o{ request_type_sla_goals : "指標"
    request_types ||--o{ request_type_sla_goals : "リクエストタイプ"
    sla_metrics ||--o{ sla_metric_goals : "指標"
    services ||--o{ sla_metrics : "サービス"
```

### SLA の指標 (`sla_metrics`)

サービスで測る時間。いつ数え始め、いつ終え、どのステータス分類の間は止めておくかを決める。新しいサービスには初回応答 (依頼の作成から最初の返信まで) と解決 (依頼の作成から解決まで、お客様の返信待ちの間は止める) を作る。1 つのサービスに 7 つまで。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 指標 ID | `id` | 保存し直しても、残した指標の ID は変わらない |
| サービス | `service_id` | |
| 名前 | `name` | サービスの中で一意 |
| 開始の条件 | `starts_on` | `REQUEST_CREATED` (依頼の作成) か `WORK_STARTED` (対応の開始) |
| 停止の条件 | `stops_on` | `FIRST_REPLY` (最初の返信)・`WORK_STARTED`・`RESOLVED` (解決) |
| 一時停止するステータス分類 | `paused_in` | この分類のステータスにいる間は数えない |
| 表示順 | `position` | |

### SLA の指標の目標 (`sla_metric_goals`)

指標の、優先度ごとのサービスの目標。目標の無い優先度の依頼には、その指標を付けない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 指標 | `metric_id` | 指標を消すと消える |
| 優先度 | `priority` | |
| 目標の分 | `target_minutes` | 営業時間で数える。1 から 60000 |

### リクエストタイプの SLA 目標 (`request_type_sla_goals`)

リクエストタイプごとに、サービスの目標を上書きする目標。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| リクエストタイプ | `request_type_id` | |
| 優先度 | `priority` | |
| 目標の分 | `target_minutes` | 1 から 60000 |
| 指標 | `metric_id` | 指標を消すと消える |

### プランの SLA を測る時間 (`plan_sla_calendars`)

サービスのプランの依頼を、どの時間で測るか。行が無いプランは、サービスの営業時間で測る。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プラン | `plan_id` | プランを消すと消える |
| 24 時間 365 日 | `around_the_clock` | 真なら、営業時間と休日を無視してすべての時間を数える |

### プランの SLA 目標 (`plan_sla_goals`)

サービスのプランごとに、リクエストタイプとサービスの目標を上書きする目標。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プラン | `plan_id` | プランを消すと消える |
| 優先度 | `priority` | |
| 目標の分 | `target_minutes` | 1 から 60000 |
| 指標 | `metric_id` | 指標を消すと消える |

### 依頼の SLA の結果 (`request_sla_results`)

依頼の指標が止まったときに残す、その指標の結果。あとで指標・目標・営業時間を変えたり消したりしても、止まった指標はこの結果で数えるので、出したレポートが変わらない。依頼を再オープンして指標がまた動き出すと消え、次に止まったときに残し直す。解決した依頼は、ここにある結果だけを数える。依頼を別のサービスへ移すと消える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | 依頼を消すと消える |
| 指標 | `metric_id` | 止まったときの指標の ID。指標を消しても結果は残るので、外部キーにしない |
| 指標の名前 | `metric_name` | 止まったときの名前。指標が残っていればいまの名前で、消えていればこの名前で数える |
| 目標の分 | `goal_minutes` | 止まったときに効いていた目標 (プラン・リクエストタイプ・サービスの順) |
| 経過時間 | `elapsed_microseconds` | 止まるまでに数えた時間 (マイクロ秒)。目標を超えていれば超過、超えていなければ達成 |

## 依頼とほかの情報の結び付き

依頼に結び付けた資産、依頼から作った記事、依頼を受け付けたサービス。結び付きは依頼の側が持つ。

```mermaid
erDiagram
    request_assets["依頼の資産"]
    request_articles["依頼から作った記事"]
    articles["記事 [selfservice]"]
    service_requests["依頼"]
    assets["資産 [configuration]"]
    articles ||--o| request_articles : "記事"
    service_requests ||--o{ request_articles : "依頼"
    assets ||--o{ request_assets : "資産"
    service_requests ||--o{ request_assets : "依頼"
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

## 対応の支援

エージェントの返信の定型文、キューの保存フィルター、お客様の満足度の評価。

```mermaid
erDiagram
    reply_templates["返信の定型文"]
    saved_queue_filters["保存フィルター"]
    satisfaction_ratings["満足度の評価"]
    services["サービス [platform]"]
    service_requests["依頼"]
    users["利用者 [platform]"]
    services ||--o{ reply_templates : "サービス"
    service_requests ||--o| satisfaction_ratings : "依頼"
    users ||--o{ saved_queue_filters : "持ち主"
```

### 返信の定型文 (`reply_templates`)

エージェントがコメントに差し込む定型文。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 定型文 ID | `id` | |
| サービス | `service_id` | |
| 名前 | `name` | サービスの中で一意 |
| 本文 | `body` | |

### 保存フィルター (`saved_queue_filters`)

エージェントがキューの絞り込み条件に名前を付けて保存したもの。共有すると、ほかのエージェントも使える。配列の条件は、空なら絞り込まない。ID の配列 (リクエストタイプ・担当者・チーム・組織・プラン) は保存した条件の値で、要素ごとの外部キーは張らない。指す先が消えても要素は残り、その要素はどの依頼にも当たらない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| フィルター ID | `id` | |
| 持ち主 | `owner_id` | |
| 名前 | `name` | 持ち主の中で一意 |
| 共有 | `shared` | |
| サービスのキー | `service_keys` | |
| リクエストタイプ | `request_type_ids` | |
| ステータス分類 | `statuses` | |
| 優先度 | `priorities` | |
| 自分が担当 | `assignee_me` | |
| 未割り当て | `assignee_unassigned` | |
| 担当者 | `assignee_ids` | |
| SLA | `sla` | `ANY` (問わない)・`AT_RISK` (期限が近い)・`BREACHED` (超過) |
| 作業の分類 | `work_categories` | |
| 検索文字列 | `search_text` | 件名や詳細に含む文字列 |
| ラベル | `labels` | |
| 報告者の文字列 | `reporter_text` | 報告者の名前・メールアドレス・組織の名前に含む文字列 |
| 作成からの日数 | `created_within_days` | この日数の間に作った依頼 (1 から 365) |
| 更新のない日数 | `not_updated_for_days` | この日数より長く更新のない依頼 (1 から 365) |
| 並び順 | `queue_order` | `RECENTLY_UPDATED`・`LEAST_RECENTLY_UPDATED`・`NEWEST`・`OLDEST`・`PRIORITY`・`ORGANIZATION` (報告者の組織の名前順) |
| チーム | `team_ids` | |
| 報告者の組織 | `organization_ids` | 報告者がどれかに入っている組織 |
| プラン | `plan_ids` | 依頼に効いた SLA のプランのどれか |

### 満足度の評価 (`satisfaction_ratings`)

解決した依頼にお客様が付ける評価。依頼ごとに 1 件。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| 評価 | `rating` | 1 から 5 |
| コメント | `comment` | |
| 評価日時 | `rated_at` | |

## 配布ファイル

主管部がサービスの画面からお客様に配るファイル。公開範囲は記事と同じ。承認が要るときは、承認を「配布ファイルの公開」の変更の依頼で受ける。

```mermaid
erDiagram
    service_files["配布ファイル"]
    service_file_customers["配布ファイルの顧客"]
    customer_companies["顧客企業 [platform]"]
    organizations["組織 [platform]"]
    service_requests["依頼"]
    services["サービス [platform]"]
    users["利用者 [platform]"]
    customer_companies |o--o{ service_file_customers : "顧客企業"
    service_files ||--o{ service_file_customers : "配布ファイル"
    organizations |o--o{ service_file_customers : "組織"
    service_requests |o--o{ service_files : "承認の依頼"
    services ||--o{ service_files : "サービス"
    users ||--o{ service_files : "登録した人"
```

### 配布ファイル (`service_files`)

サービスに付く配布ファイル。主管部の責任者が指定した顧客かスタッフだけに配るときは登録と同時に公開中、それ以外は承認待ちで登録し、承認の結果で公開中か却下になる。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 配布ファイル ID | `id` | |
| サービス | `service_id` | サービスを消すと一緒に消える |
| 題名 | `title` | 1 から 200 文字 |
| ファイル名 | `file_name` | 依頼の添付と同じく、制御文字と `/`・`\` を `_` に置き換えたもの |
| 種類 | `content_type` | |
| 大きさ | `size` | バイト数。10 MB まで |
| 中身 | `content` | |
| 公開範囲 | `audience` | `PUBLIC` (一般公開)・`CONTRACTED` (サービスを契約している顧客)・`CUSTOMERS` (指定した顧客)・`STAFF` (スタッフだけ) |
| 状態 | `state` | `AWAITING_APPROVAL` (承認待ち)・`PUBLISHED` (公開中)・`DECLINED` (却下) |
| 承認の依頼 | `approval_request_id` | 承認を受けた変更の依頼。承認が要らなかったときと、依頼を消したときは空 |
| 登録した人 | `uploader_id` | |
| 登録日時 | `uploaded_at` | |
| 公開の期限 | `expires_at` | 過ぎるとお客様には見えない。空なら期限なし |

### 配布ファイルの顧客 (`service_file_customers`)

公開範囲が指定した顧客の配布ファイルを読める顧客企業か組織。どちらか一方を持つ。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 配布ファイル | `file_id` | |
| 顧客企業 | `company_id` | |
| 組織 | `organization_id` | |

## 保存期間と削除の保留

終わった依頼や古い添付ファイル、公開の期限を過ぎた配布ファイルを消すまでの期間と、期間を過ぎても消さない保留。毎日 1 回、期間を過ぎたものを消す。

```mermaid
erDiagram
    retention_policies["データの保存期間"]
    legal_holds["削除の保留"]
    customer_companies["顧客企業 [platform]"]
    users["利用者 [platform]"]
    service_requests["依頼"]
    customer_companies |o--o| legal_holds : "顧客企業"
    users ||--o{ legal_holds : "保留した人"
    service_requests |o--o| legal_holds : "依頼"
    users ||--o{ retention_policies : "決めた人"
```

### データの保存期間 (`retention_policies`)

アプリ全体で 1 行だけ。行が無ければ何も消さない。管理者が決める。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 1 行目の印 | `id` | いつも真 |
| 依頼の保存年数 | `request_years` | 1 から 30 年。解決か完了の依頼のうち、最後の更新からこの年数が過ぎたものを消す |
| 添付ファイルの保存年数 | `attachment_years` | 1 年から依頼の保存年数まで。アップロードからこの年数が過ぎた添付ファイルを消す |
| 配布ファイルを残す日数 | `service_file_days` | 0 から 3650 日。公開の期限からこの日数が過ぎた配布ファイルを消す |
| 決めた人 | `set_by` | 監査ログに残す削除の記録は、この人の名前で残す |
| 契約の終わった顧客企業のデータを残す日数 | `ended_company_days` | 0 から 3650 日。すべての契約が終わった顧客企業は、最後の契約の終わりからこの日数が過ぎたら、依頼と資産を消し、その会社だけに所属するお客様の名前とメールアドレスを消す |

### 削除の保留 (`legal_holds`)

保存期間を過ぎても消さない顧客企業か依頼。どちらか一方を持ち、同じものは 1 つだけ。顧客企業を保留すると、その会社のお客様が出した依頼と、その会社か組織に共有した依頼を消さない。顧客企業や依頼を消すと消える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 保留 ID | `id` | |
| 顧客企業 | `company_id` | |
| 依頼 | `request_id` | |
| 保留した人 | `placed_by` | |
| 保留した日時 | `placed_at` | |

## 委託先

メーカーや回線事業者など、依頼の対応を頼む外部の会社の一覧と、依頼ごとの委託先と先方の問い合わせ番号。

```mermaid
erDiagram
    vendors["委託先"]
    request_vendors["依頼の委託先"]
    service_requests["依頼"]
    service_requests ||--o| request_vendors : "依頼"
    vendors ||--o{ request_vendors : "委託先"
```

### 委託先 (`vendors`)

メーカーや回線事業者など、依頼の対応を頼む外部の会社。管理者が決める。依頼に記録されている委託先は消せない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 委託先 ID | `id` | |
| 名前 | `name` | 1〜100 文字で一意 |
| 連絡先 | `contact` | 電話番号やサポートの窓口など。500 文字まで。空でもよい |

### 依頼の委託先 (`request_vendors`)

依頼ごとに 1 つ。スタッフが記録し、お客様には見せない。依頼を消すと消える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| 委託先 | `vendor_id` | |
| 先方の問い合わせ番号 | `reference` | 委託先が付けた番号。100 文字まで。空でもよい |

## 定期作業

決まった間隔で依頼を自動で作る、サービスごとの予定。

```mermaid
erDiagram
    recurring_works["定期作業"]
    users["利用者 [platform]"]
    request_types["リクエストタイプ [platform]"]
    services["サービス [platform]"]
    users ||--o{ recurring_works : "報告者"
    request_types ||--o{ recurring_works : "リクエストタイプ"
    services ||--o{ recurring_works : "サービス"
```

### 定期作業 (`recurring_works`)

サービスごとの、決まった間隔で依頼を作る予定。主管部の責任者と管理者が決める。サービスかリクエストタイプを消すと消える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 定期作業 ID | `id` | |
| サービス | `service_id` | |
| リクエストタイプ | `request_type_id` | 作る依頼の種類 |
| 件名 | `summary` | 1〜255 文字。{年月} と {日付} を作る日の値に置き換える |
| 詳細 | `details` | 10,000 文字まで |
| 報告者 | `reporter_id` | サービスを扱うスタッフか、サービスを使えるお客様 |
| 優先度 | `priority` | |
| 繰り返し | `frequency` | DAILY (毎日)、WEEKLY (毎週)、MONTHLY (毎月) |
| 曜日 | `weekday` | 毎週のときだけ |
| 日 | `month_day` | 毎月のときだけ。1〜31。月の日数より大きければ月末 |
| 間隔 (か月) | `interval_months` | 毎月のときは 1〜12、ほかは 1。開始日の月から数える |
| 時刻 | `time_of_day` | 主管部のカレンダーの時間帯で |
| 開始日 | `starts_on` | |
| 終了日 | `ends_on` | 空なら終わらない |
| 休みの日の扱い | `holiday_policy` | KEEP (そのまま作る)、SKIP (作らない)、BEFORE (前の営業日)、AFTER (次の営業日)。営業日は主管部のカレンダーで決める |
| 有効 | `enabled` | 止めると作らない |
| 次に作る日時 | `next_run_at` | 止めたときと、終了日を過ぎたときは空 |

## 物理設計

この節は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は前半の論理設計から取る。CI はマイグレーションとこの節が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](README.md) にある。

### 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`service_requests`](#service_requests) | 依頼 | 依頼 | `V4__create_service_requests.sql` |
| [`request_activity`](#request_activity) | 依頼の履歴 | 依頼 | `V5__add_request_handling.sql` |
| [`activity_mentions`](#activity_mentions) | メンション | 依頼 | `V44__create_activity_mentions.sql` |
| [`attachments`](#attachments) | 添付ファイル | 依頼 | `V35__create_attachments.sql` |
| [`request_participants`](#request_participants) | 依頼の関係者 | 依頼 | `V24__create_request_participants.sql` |
| [`request_mail_copies`](#request_mail_copies) | 依頼のメールの共有先 | 依頼 | `V142__add_request_mail_copies.sql` |
| [`request_labels`](#request_labels) | 依頼のラベル | 依頼 | `V41__create_request_labels.sql` |
| [`request_links`](#request_links) | 依頼の関連 | 依頼 | `V25__create_request_links.sql` |
| [`request_key_aliases`](#request_key_aliases) | 依頼の元の番号 | 依頼 | `V109__create_request_key_aliases.sql` |
| [`request_approvals`](#request_approvals) | 依頼の承認 | 承認 | `V13__create_approvals.sql` |
| [`request_approval_approvers`](#request_approval_approvers) | 依頼の承認者 | 承認 | `V13__create_approvals.sql` |
| [`approval_delegations`](#approval_delegations) | 承認の代理 | 承認 | `V134__add_approval_delegations.sql` |
| [`staff_fields`](#staff_fields) | スタッフ用の項目 | スタッフ用の項目とタスク | `V50__create_staff_fields.sql` |
| [`staff_field_values`](#staff_field_values) | スタッフ用の項目の値 | スタッフ用の項目とタスク | `V50__create_staff_fields.sql` |
| [`request_type_tasks`](#request_type_tasks) | リクエストタイプのタスクのテンプレート | スタッフ用の項目とタスク | `V80__add_task_templates.sql` |
| [`request_tasks`](#request_tasks) | 依頼のタスク | スタッフ用の項目とタスク | `V79__create_request_tasks.sql` |
| [`request_assessments`](#request_assessments) | 依頼の影響度と緊急度 | スタッフ用の項目とタスク | `V83__create_request_assessments.sql` |
| [`sla_metrics`](#sla_metrics) | SLA の指標 | SLA | `V61__create_sla_metrics.sql` |
| [`sla_metric_goals`](#sla_metric_goals) | SLA の指標の目標 | SLA | `V61__create_sla_metrics.sql` |
| [`request_type_sla_goals`](#request_type_sla_goals) | リクエストタイプの SLA 目標 | SLA | `V60__create_request_type_sla_goals.sql` |
| [`plan_sla_calendars`](#plan_sla_calendars) | プランの SLA を測る時間 | SLA | `V96__apply_plan_service_levels.sql` |
| [`plan_sla_goals`](#plan_sla_goals) | プランの SLA 目標 | SLA | `V96__apply_plan_service_levels.sql` |
| [`request_sla_results`](#request_sla_results) | 依頼の SLA の結果 | SLA | `V139__keep_sla_results.sql` |
| [`request_assets`](#request_assets) | 依頼の資産 | 依頼とほかの情報の結び付き | `V20__create_assets.sql` |
| [`request_articles`](#request_articles) | 依頼から作った記事 | 依頼とほかの情報の結び付き | `V85__create_request_articles.sql` |
| [`reply_templates`](#reply_templates) | 返信の定型文 | 対応の支援 | `V43__create_reply_templates.sql` |
| [`saved_queue_filters`](#saved_queue_filters) | 保存フィルター | 対応の支援 | `V10__create_saved_queue_filters.sql` |
| [`satisfaction_ratings`](#satisfaction_ratings) | 満足度の評価 | 対応の支援 | `V22__create_satisfaction_ratings.sql` |
| [`service_files`](#service_files) | 配布ファイル | 配布ファイル | `V129__add_service_files.sql` |
| [`service_file_customers`](#service_file_customers) | 配布ファイルの顧客 | 配布ファイル | `V129__add_service_files.sql` |
| [`retention_policies`](#retention_policies) | データの保存期間 | 保存期間と削除の保留 | `V143__add_retention.sql` |
| [`legal_holds`](#legal_holds) | 削除の保留 | 保存期間と削除の保留 | `V143__add_retention.sql` |
| [`vendors`](#vendors) | 委託先 | 委託先 | `V146__add_vendors.sql` |
| [`request_vendors`](#request_vendors) | 依頼の委託先 | 委託先 | `V146__add_vendors.sql` |
| [`recurring_works`](#recurring_works) | 定期作業 | 定期作業 | `V147__add_recurring_works.sql` |

### 依頼 の表

#### service_requests

論理名: 依頼 / 主題領域: 依頼 / 作成したマイグレーション: `V4__create_service_requests.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 依頼 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
| 3 | `number` | 番号 | `integer` | NOT NULL |  |  |
| 4 | `request_type_id` | リクエストタイプ | `uuid` | NULL |  | FK |
| 5 | `request_type_name` | リクエストタイプ名 | `text` | NOT NULL |  |  |
| 6 | `summary` | 件名 | `text` | NOT NULL |  |  |
| 7 | `details` | 詳細 | `text` | NOT NULL | `''::text` |  |
| 8 | `answers` | 回答 | `jsonb` | NOT NULL | `'[]'::jsonb` |  |
| 9 | `reporter_id` | 報告者 | `uuid` | NOT NULL |  | FK |
| 10 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 11 | `priority` | 優先度 | `text` | NOT NULL | `'MEDIUM'::text` |  |
| 12 | `assignee_id` | 担当者 | `uuid` | NULL |  | FK |
| 13 | `updated_at` | 更新日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 14 | `shared_with` | 共有先の組織 | `uuid` | NULL |  | FK |
| 15 | `status_id` | ステータス | `uuid` | NOT NULL |  | FK |
| 16 | `work_category` | 作業の分類 | `text` | NOT NULL | `'SERVICE_REQUEST'::text` |  |
| 17 | `change_risk` | 変更のリスク | `text` | NULL |  |  |
| 18 | `planned_start` | 変更の開始予定 | `timestamp with time zone` | NULL |  |  |
| 19 | `planned_end` | 変更の終了予定 | `timestamp with time zone` | NULL |  |  |
| 20 | `team_id` | 担当チーム | `uuid` | NULL |  | FK |
| 21 | `shared_with_company` | 共有先の顧客企業 | `uuid` | NULL |  | FK |
| 22 | `plan_id` | SLA のプラン | `uuid` | NULL |  | FK |
| 23 | `contract_id` | 適用した契約 | `uuid` | NULL |  | FK |
| 24 | `original_key` | 元の番号 | `text` | NULL |  |  |
| 25 | `original_reporter` | 元の報告者 | `text` | NULL |  |  |
| 26 | `original_customer` | 元の顧客 | `text` | NULL |  |  |
| 27 | `original_assignee` | 元の担当者 | `text` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `service_requests_answers_is_array` | 検査 |  | `CHECK ((jsonb_typeof(answers) = 'array'::text))` |
| `service_requests_change_ends_after_it_starts` | 検査 |  | `CHECK ((planned_end > planned_start))` |
| `service_requests_change_plan_is_whole` | 検査 |  | `CHECK ((((change_risk IS NULL) = (planned_start IS NULL)) AND ((planned_start IS NULL) = (planned_end IS NULL))))` |
| `service_requests_change_risk_is_known` | 検査 |  | `CHECK ((change_risk = ANY (ARRAY['LOW'::text, 'MEDIUM'::text, 'HIGH'::text])))` |
| `service_requests_imported_from_the_migration_account` | 検査 |  | `CHECK (((original_key IS NOT NULL) = (reporter_id = '00000000-0000-4000-8000-000000000001'::uuid)))` |
| `service_requests_number_is_positive` | 検査 |  | `CHECK ((number > 0))` |
| `service_requests_only_changes_are_planned` | 検査 |  | `CHECK (((change_risk IS NULL) OR (work_category = 'CHANGE'::text)))` |
| `service_requests_original_fits` | 検査 |  | `CHECK ((((char_length(original_key) >= 1) AND (char_length(original_key) <= 100)) AND (char_length(original_reporter) <= 255) AND (char_length(original_customer) <= 255) AND (char_length(original_assignee) <= 255)))` |
| `service_requests_original_only_when_imported` | 検査 |  | `CHECK (((original_key IS NOT NULL) OR ((original_reporter IS NULL) AND (original_customer IS NULL) AND (original_assignee IS NULL))))` |
| `service_requests_priority_is_known` | 検査 |  | `CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text])))` |
| `service_requests_shared_with_one` | 検査 |  | `CHECK ((num_nonnulls(shared_with, shared_with_company) <= 1))` |
| `service_requests_work_category_is_known` | 検査 |  | `CHECK ((work_category = ANY (ARRAY['SERVICE_REQUEST'::text, 'INCIDENT'::text, 'PROBLEM'::text, 'CHANGE'::text])))` |
| `service_requests_assignee_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (assignee_id) REFERENCES users(id)` |
| `service_requests_contract_id_fkey` | 外部キー | [`contracts`](configuration.md#contracts) [configuration] | `FOREIGN KEY (contract_id) REFERENCES contracts(id)` |
| `service_requests_plan_id_fkey` | 外部キー | [`service_plans`](configuration.md#service_plans) [configuration] | `FOREIGN KEY (plan_id) REFERENCES service_plans(id)` |
| `service_requests_reporter_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (reporter_id) REFERENCES users(id)` |
| `service_requests_request_type_in_same_service` | 外部キー | [`request_types`](platform.md#request_types) [platform] | `FOREIGN KEY (request_type_id, service_id) REFERENCES request_types(id, service_id) ON DELETE SET NULL (request_type_id)` |
| `service_requests_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id)` |
| `service_requests_shared_with_company_fkey` | 外部キー | [`customer_companies`](platform.md#customer_companies) [platform] | `FOREIGN KEY (shared_with_company) REFERENCES customer_companies(id) ON DELETE SET NULL` |
| `service_requests_shared_with_fkey` | 外部キー | [`organizations`](platform.md#organizations) [platform] | `FOREIGN KEY (shared_with) REFERENCES organizations(id) ON DELETE SET NULL (shared_with)` |
| `service_requests_status_in_same_service` | 外部キー | [`workflow_statuses`](platform.md#workflow_statuses) [platform] | `FOREIGN KEY (status_id, service_id) REFERENCES workflow_statuses(id, service_id)` |
| `service_requests_team_id_fkey` | 外部キー | [`teams`](platform.md#teams) [platform] | `FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE SET NULL (team_id)` |
| `service_requests_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `service_requests_assignee` |  |  | `btree (assignee_id, updated_at DESC)` |
| `service_requests_contract` |  |  | `btree (contract_id)` |
| `service_requests_original_key` | 一意 |  | `btree (service_id, original_key) WHERE (original_key IS NOT NULL)` |
| `service_requests_pkey` | 一意 | 制約 | `btree (id)` |
| `service_requests_plan` |  |  | `btree (plan_id)` |
| `service_requests_planned_start` |  |  | `btree (planned_start) WHERE (planned_start IS NOT NULL)` |
| `service_requests_reporter` |  |  | `btree (reporter_id, created_at DESC)` |
| `service_requests_request_type_in_same_service_idx` |  |  | `btree (request_type_id, service_id)` |
| `service_requests_service_number_key` | 一意 |  | `btree (service_id, number)` |
| `service_requests_shared_with` |  |  | `btree (shared_with, updated_at DESC)` |
| `service_requests_shared_with_company` |  |  | `btree (shared_with_company)` |
| `service_requests_status` |  |  | `btree (status_id, service_id, updated_at DESC)` |
| `service_requests_team_id_idx` |  |  | `btree (team_id)` |

#### request_activity

論理名: 依頼の履歴 / 主題領域: 依頼 / 作成したマイグレーション: `V5__add_request_handling.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 履歴 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |
| 3 | `actor_id` | 操作した人 | `uuid` | NULL |  | FK |
| 4 | `kind` | 種類 | `text` | NOT NULL |  |  |
| 5 | `from_value` | 変更前の値 | `text` | NULL |  |  |
| 6 | `to_value` | 変更後の値 | `text` | NULL |  |  |
| 7 | `body` | 本文 | `text` | NULL |  |  |
| 8 | `internal` | 社内メモ | `boolean` | NOT NULL | `false` |  |
| 9 | `created_at` | 日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 10 | `from_user_id` | 変更前の利用者 | `uuid` | NULL |  | FK |
| 11 | `to_user_id` | 変更後の利用者 | `uuid` | NULL |  | FK |
| 12 | `from_name` | 変更前の名前 | `text` | NULL |  |  |
| 13 | `to_name` | 変更後の名前 | `text` | NULL |  |  |
| 14 | `rule_name` | 自動化のルール名 | `text` | NULL |  |  |
| 15 | `edited_at` | 編集日時 | `timestamp with time zone` | NULL |  |  |
| 16 | `deleted` | 削除済み | `boolean` | NOT NULL | `false` |  |
| 17 | `reply_review` | 回答の承認 | `text` | NULL |  |  |
| 18 | `reviewer_id` | 承認・却下した人 | `uuid` | NULL |  | FK |
| 19 | `decline_reason` | 却下の理由 | `text` | NULL |  |  |
| 20 | `mail_copy` | メールの共有先 | `text` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_activity_comment_has_body` | 検査 |  | `CHECK (((kind = 'COMMENTED'::text) = (body IS NOT NULL)))` |
| `request_activity_decided_reviews_have_a_reviewer` | 検査 |  | `CHECK (((reviewer_id IS NOT NULL) = COALESCE((reply_review = ANY (ARRAY['APPROVED'::text, 'DECLINED'::text])), false)))` |
| `request_activity_declined_reviews_have_a_reason` | 検査 |  | `CHECK (((decline_reason IS NOT NULL) = COALESCE((reply_review = 'DECLINED'::text), false)))` |
| `request_activity_deleted_comments_are_empty` | 検査 |  | `CHECK (((NOT deleted) OR (body = ''::text)))` |
| `request_activity_has_one_actor` | 検査 |  | `CHECK ((num_nonnulls(actor_id, rule_name, mail_copy) = 1))` |
| `request_activity_kind_is_known` | 検査 |  | `CHECK ((kind = ANY (ARRAY['STATUS_CHANGED'::text, 'ASSIGNEE_CHANGED'::text, 'PRIORITY_CHANGED'::text, 'COMMENTED'::text, 'APPROVAL_DECIDED'::text, 'CHANGE_PLANNED'::text, 'LABELS_CHANGED'::text, 'TEAM_CHANGED'::text, 'MOVED'::text])))` |
| `request_activity_names_fit_the_kind` | 検査 |  | `CHECK ( CASE kind WHEN 'STATUS_CHANGED'::text THEN ((from_name IS NOT NULL) AND (to_name IS NOT NULL)) WHEN 'MOVED'::text THEN ((from_name IS NOT NULL) AND (to_name IS NOT NULL)) WHEN 'TEAM_CHANGED'::text THEN true ELSE ((from_name IS NULL) AND (to_name IS NULL)) END)` |
| `request_activity_only_comments_are_internal` | 検査 |  | `CHECK (((kind = 'COMMENTED'::text) OR (NOT internal)))` |
| `request_activity_only_comments_change` | 検査 |  | `CHECK (((kind = 'COMMENTED'::text) OR ((edited_at IS NULL) AND (NOT deleted))))` |
| `request_activity_only_replies_are_reviewed` | 検査 |  | `CHECK (((reply_review IS NULL) OR ((kind = 'COMMENTED'::text) AND (NOT internal))))` |
| `request_activity_reply_review_is_known` | 検査 |  | `CHECK ((reply_review = ANY (ARRAY['PENDING'::text, 'APPROVED'::text, 'DECLINED'::text])))` |
| `request_activity_values_fit_the_kind` | 検査 |  | `CHECK ( CASE kind WHEN 'ASSIGNEE_CHANGED'::text THEN ((from_value IS NULL) AND (to_value IS NULL) AND (from_user_id IS DISTINCT FROM to_user_id)) WHEN 'COMMENTED'::text THEN ((from_value IS NULL) AND (to_value IS NULL) AND (from_user_id IS NULL) AND (to_user_id IS NULL)) WHEN 'APPROVAL_DECIDED'::text THEN ((from_value IS NULL) AND (to_value = ANY (ARRAY['APPROVED'::text, 'DECLINED'::text])) AND (from_user_id IS NULL)) WHEN 'CHANGE_PLANNED'::text THEN ((from_value IS NULL) AND (to_value = ANY (ARRAY['LOW'::text, 'MEDIUM'::text, 'HIGH'::text])) AND (from_user_id IS NULL) AND (to_user_id IS NULL)) WHEN 'LABELS_CHANGED'::text THEN ((from_value IS NOT NULL) AND (to_value IS NOT NULL) AND (from_value <> to_value) AND (from_user_id IS NULL) AND (to_user_id IS NULL)) WHEN 'TEAM_CHANGED'::text THEN ((from_value IS NULL) AND (to_value IS NULL) AND (from_name IS DISTINCT FROM to_name) AND (from_user_id IS NULL) AND (to_user_id IS NULL)) ELSE ((from_value IS NOT NULL) AND (to_value IS NOT NULL) AND (from_user_id IS NULL) AND (to_user_id IS NULL)) END)` |
| `request_activity_actor_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (actor_id) REFERENCES users(id)` |
| `request_activity_from_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (from_user_id) REFERENCES users(id)` |
| `request_activity_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_activity_reviewer_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (reviewer_id) REFERENCES users(id)` |
| `request_activity_to_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (to_user_id) REFERENCES users(id)` |
| `request_activity_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_activity_actor_id_idx` |  |  | `btree (actor_id)` |
| `request_activity_from_user_id_idx` |  |  | `btree (from_user_id)` |
| `request_activity_pending_replies_idx` |  |  | `btree (request_id) WHERE (reply_review = 'PENDING'::text)` |
| `request_activity_pkey` | 一意 | 制約 | `btree (id)` |
| `request_activity_request` |  |  | `btree (request_id, created_at, id)` |
| `request_activity_reviewer_id_idx` |  |  | `btree (reviewer_id)` |
| `request_activity_to_user_id_idx` |  |  | `btree (to_user_id)` |

#### activity_mentions

論理名: メンション / 主題領域: 依頼 / 作成したマイグレーション: `V44__create_activity_mentions.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `activity_id` | コメント | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 利用者 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `activity_mentions_activity_id_fkey` | 外部キー | [`request_activity`](#request_activity) | `FOREIGN KEY (activity_id) REFERENCES request_activity(id) ON DELETE CASCADE` |
| `activity_mentions_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (user_id) REFERENCES users(id)` |
| `activity_mentions_pkey` | 主キー |  | `PRIMARY KEY (activity_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `activity_mentions_pkey` | 一意 | 制約 | `btree (activity_id, user_id)` |
| `activity_mentions_user_id_idx` |  |  | `btree (user_id)` |

#### attachments

論理名: 添付ファイル / 主題領域: 依頼 / 作成したマイグレーション: `V35__create_attachments.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 添付ファイル ID | `uuid` | NOT NULL |  | PK |
| 2 | `uploader_id` | アップロードした人 | `uuid` | NOT NULL |  | FK |
| 3 | `activity_id` | コメント | `uuid` | NULL |  | FK |
| 4 | `file_name` | ファイル名 | `text` | NOT NULL |  |  |
| 5 | `content_type` | 種類 | `text` | NOT NULL |  |  |
| 6 | `size_bytes` | 大きさ | `integer` | NOT NULL |  |  |
| 7 | `content` | 内容 | `bytea` | NOT NULL |  |  |
| 8 | `uploaded_at` | アップロード日時 | `timestamp with time zone` | NOT NULL | `clock_timestamp()` |  |
| 9 | `request_id` | 依頼 | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `attachments_on_a_request_or_a_comment` | 検査 |  | `CHECK (((request_id IS NULL) OR (activity_id IS NULL)))` |
| `attachments_size_matches_content` | 検査 |  | `CHECK (((size_bytes > 0) AND (size_bytes = octet_length(content))))` |
| `attachments_activity_id_fkey` | 外部キー | [`request_activity`](#request_activity) | `FOREIGN KEY (activity_id) REFERENCES request_activity(id) ON DELETE CASCADE` |
| `attachments_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `attachments_uploader_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (uploader_id) REFERENCES users(id)` |
| `attachments_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `attachments_activity_id_idx` |  |  | `btree (activity_id)` |
| `attachments_pkey` | 一意 | 制約 | `btree (id)` |
| `attachments_request_id_idx` |  |  | `btree (request_id)` |
| `attachments_uploaded_at_idx` |  |  | `btree (uploaded_at)` |
| `attachments_uploader_id_idx` |  |  | `btree (uploader_id)` |

#### request_participants

論理名: 依頼の関係者 / 主題領域: 依頼 / 作成したマイグレーション: `V24__create_request_participants.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 関係者 | `uuid` | NOT NULL |  | FK, PK |
| 3 | `added_at` | 追加日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_participants_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_participants_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (user_id) REFERENCES users(id)` |
| `request_participants_pkey` | 主キー |  | `PRIMARY KEY (request_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_participants_pkey` | 一意 | 制約 | `btree (request_id, user_id)` |
| `request_participants_user_id_idx` |  |  | `btree (user_id)` |

#### request_mail_copies

論理名: 依頼のメールの共有先 / 主題領域: 依頼 / 作成したマイグレーション: `V142__add_request_mail_copies.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `email` | メールアドレス | `text` | NOT NULL |  | PK |
| 3 | `added_at` | 追加日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_mail_copies_email_is_lowercase` | 検査 |  | `CHECK ((email = lower(email)))` |
| `request_mail_copies_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_mail_copies_pkey` | 主キー |  | `PRIMARY KEY (request_id, email)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_mail_copies_pkey` | 一意 | 制約 | `btree (request_id, email)` |

#### request_labels

論理名: 依頼のラベル / 主題領域: 依頼 / 作成したマイグレーション: `V41__create_request_labels.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `label` | ラベル | `text` | NOT NULL |  | PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_labels_label_check` | 検査 |  | `CHECK (((label <> ''::text) AND (length(label) <= 50) AND (label !~ '\s'::text)))` |
| `request_labels_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_labels_pkey` | 主キー |  | `PRIMARY KEY (request_id, label)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_labels_label_idx` |  |  | `btree (label)` |
| `request_labels_pkey` | 一意 | 制約 | `btree (request_id, label)` |

#### request_links

論理名: 依頼の関連 / 主題領域: 依頼 / 作成したマイグレーション: `V25__create_request_links.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 関連 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `from_id` | 関連元の依頼 | `uuid` | NOT NULL |  | FK, UQ |
| 3 | `to_id` | 関連先の依頼 | `uuid` | NOT NULL |  | FK, UQ |
| 4 | `kind` | 種類 | `text` | NOT NULL |  |  |
| 5 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_links_kind_is_known` | 検査 |  | `CHECK ((kind = ANY (ARRAY['RELATES'::text, 'DUPLICATES'::text, 'BLOCKS'::text, 'CAUSED_BY'::text, 'FIXED_BY'::text])))` |
| `request_links_not_to_itself` | 検査 |  | `CHECK ((from_id <> to_id))` |
| `request_links_from_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (from_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_links_to_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (to_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_links_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `request_links_once` | 一意 |  | `UNIQUE (from_id, to_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_links_once` | 一意 | 制約 | `btree (from_id, to_id)` |
| `request_links_one_cause` | 一意 |  | `btree (from_id) WHERE (kind = 'CAUSED_BY'::text)` |
| `request_links_one_fix` | 一意 |  | `btree (from_id) WHERE (kind = 'FIXED_BY'::text)` |
| `request_links_pkey` | 一意 | 制約 | `btree (id)` |
| `request_links_to_id_idx` |  |  | `btree (to_id)` |

#### request_key_aliases

論理名: 依頼の元の番号 / 主題領域: 依頼 / 作成したマイグレーション: `V109__create_request_key_aliases.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `service_id` | サービス | `uuid` | NOT NULL |  | FK, PK |
| 2 | `number` | 連番 | `integer` | NOT NULL |  | PK |
| 3 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_key_aliases_number_is_positive` | 検査 |  | `CHECK ((number > 0))` |
| `request_key_aliases_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_key_aliases_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id)` |
| `request_key_aliases_pkey` | 主キー |  | `PRIMARY KEY (service_id, number)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_key_aliases_pkey` | 一意 | 制約 | `btree (service_id, number)` |
| `request_key_aliases_request_id_idx` |  |  | `btree (request_id)` |

### 承認 の表

#### request_approvals

論理名: 依頼の承認 / 主題領域: 承認 / 作成したマイグレーション: `V13__create_approvals.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 承認 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |
| 3 | `status_id` | 承認を待つステータス | `uuid` | NOT NULL |  | FK |
| 4 | `approved_status_id` | 承認したときのステータス | `uuid` | NOT NULL |  | FK |
| 5 | `declined_status_id` | 却下したときのステータス | `uuid` | NOT NULL |  | FK |
| 6 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 7 | `approvals_needed` | 必要な承認の数 | `integer` | NOT NULL | `1` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_approvals_approvals_needed_in_range` | 検査 |  | `CHECK (((approvals_needed >= 1) AND (approvals_needed <= 10)))` |
| `request_approvals_approved_status_id_fkey` | 外部キー | [`workflow_statuses`](platform.md#workflow_statuses) [platform] | `FOREIGN KEY (approved_status_id) REFERENCES workflow_statuses(id) ON DELETE CASCADE` |
| `request_approvals_declined_status_id_fkey` | 外部キー | [`workflow_statuses`](platform.md#workflow_statuses) [platform] | `FOREIGN KEY (declined_status_id) REFERENCES workflow_statuses(id) ON DELETE CASCADE` |
| `request_approvals_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_approvals_status_id_fkey` | 外部キー | [`workflow_statuses`](platform.md#workflow_statuses) [platform] | `FOREIGN KEY (status_id) REFERENCES workflow_statuses(id) ON DELETE CASCADE` |
| `request_approvals_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_approvals_approved_status_id_idx` |  |  | `btree (approved_status_id)` |
| `request_approvals_declined_status_id_idx` |  |  | `btree (declined_status_id)` |
| `request_approvals_one_per_request` | 一意 |  | `btree (request_id)` |
| `request_approvals_pkey` | 一意 | 制約 | `btree (id)` |
| `request_approvals_status_id_idx` |  |  | `btree (status_id)` |

#### request_approval_approvers

論理名: 依頼の承認者 / 主題領域: 承認 / 作成したマイグレーション: `V13__create_approvals.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `approval_id` | 承認 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 承認者 | `uuid` | NOT NULL |  | FK, PK |
| 3 | `approved_at` | 承認日時 | `timestamp with time zone` | NULL |  |  |
| 4 | `decided_by` | 承認した人 | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_approval_approvers_decided_with_its_time` | 検査 |  | `CHECK (((approved_at IS NULL) = (decided_by IS NULL)))` |
| `request_approval_approvers_approval_id_fkey` | 外部キー | [`request_approvals`](#request_approvals) | `FOREIGN KEY (approval_id) REFERENCES request_approvals(id) ON DELETE CASCADE` |
| `request_approval_approvers_decided_by_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (decided_by) REFERENCES users(id)` |
| `request_approval_approvers_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `request_approval_approvers_pkey` | 主キー |  | `PRIMARY KEY (approval_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_approval_approvers_decided_by` |  |  | `btree (decided_by)` |
| `request_approval_approvers_pkey` | 一意 | 制約 | `btree (approval_id, user_id)` |
| `request_approval_approvers_user_id_idx` |  |  | `btree (user_id)` |

#### approval_delegations

論理名: 承認の代理 / 主題領域: 承認 / 作成したマイグレーション: `V134__add_approval_delegations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `user_id` | 承認者 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `delegate_id` | 代理 | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `approval_delegations_not_to_oneself` | 検査 |  | `CHECK ((delegate_id <> user_id))` |
| `approval_delegations_delegate_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (delegate_id) REFERENCES users(id) ON DELETE CASCADE` |
| `approval_delegations_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `approval_delegations_pkey` | 主キー |  | `PRIMARY KEY (user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `approval_delegations_delegate` |  |  | `btree (delegate_id)` |
| `approval_delegations_pkey` | 一意 | 制約 | `btree (user_id)` |

### スタッフ用の項目とタスク の表

#### staff_fields

論理名: スタッフ用の項目 / 主題領域: スタッフ用の項目とタスク / 作成したマイグレーション: `V50__create_staff_fields.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | フィールド ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK, UQ |
| 3 | `label` | ラベル | `text` | NOT NULL |  | UQ |
| 4 | `kind` | 種類 | `text` | NOT NULL |  |  |
| 5 | `options` | 選択肢 | `text[]` | NOT NULL | `'{}'::text[]` |  |
| 6 | `position` | 表示順 | `integer` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `staff_fields_kind_is_known` | 検査 |  | `CHECK ((kind = ANY (ARRAY['SHORT_TEXT'::text, 'LONG_TEXT'::text, 'SELECT'::text, 'MULTI_SELECT'::text, 'DATE'::text, 'NUMBER'::text, 'CHECKBOX'::text, 'USER'::text])))` |
| `staff_fields_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `staff_fields_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `staff_fields_service_id_label_key` | 一意 |  | `UNIQUE (service_id, label) DEFERRABLE INITIALLY DEFERRED` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `staff_fields_pkey` | 一意 | 制約 | `btree (id)` |
| `staff_fields_service_id_label_key` | 一意 | 制約 | `btree (service_id, label)` |

#### staff_field_values

論理名: スタッフ用の項目の値 / 主題領域: スタッフ用の項目とタスク / 作成したマイグレーション: `V50__create_staff_fields.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `field_id` | フィールド | `uuid` | NOT NULL |  | FK, PK |
| 3 | `value` | 値 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `staff_field_values_field_id_fkey` | 外部キー | [`staff_fields`](#staff_fields) | `FOREIGN KEY (field_id) REFERENCES staff_fields(id) ON DELETE CASCADE` |
| `staff_field_values_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `staff_field_values_pkey` | 主キー |  | `PRIMARY KEY (request_id, field_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `staff_field_values_field_id_idx` |  |  | `btree (field_id)` |
| `staff_field_values_pkey` | 一意 | 制約 | `btree (request_id, field_id)` |

#### request_type_tasks

論理名: リクエストタイプのタスクのテンプレート / 主題領域: スタッフ用の項目とタスク / 作成したマイグレーション: `V80__add_task_templates.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | テンプレート ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `request_type_id` | リクエストタイプ | `uuid` | NOT NULL |  | FK, UQ |
| 3 | `position` | 表示順 | `integer` | NOT NULL |  | UQ |
| 4 | `title` | タイトル | `text` | NOT NULL |  |  |
| 5 | `team_id` | チーム | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_type_tasks_title_is_not_blank` | 検査 |  | `CHECK ((btrim(title) <> ''::text))` |
| `request_type_tasks_request_type_id_fkey` | 外部キー | [`request_types`](platform.md#request_types) [platform] | `FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE` |
| `request_type_tasks_team_id_fkey` | 外部キー | [`teams`](platform.md#teams) [platform] | `FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE SET NULL (team_id)` |
| `request_type_tasks_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `request_type_tasks_request_type_id_position_key` | 一意 |  | `UNIQUE (request_type_id, "position")` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_type_tasks_pkey` | 一意 | 制約 | `btree (id)` |
| `request_type_tasks_request_type_id_position_key` | 一意 | 制約 | `btree (request_type_id, "position")` |
| `request_type_tasks_team_id_idx` |  |  | `btree (team_id)` |

#### request_tasks

論理名: 依頼のタスク / 主題領域: スタッフ用の項目とタスク / 作成したマイグレーション: `V79__create_request_tasks.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | タスク ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |
| 3 | `title` | タイトル | `text` | NOT NULL |  |  |
| 4 | `team_id` | チーム | `uuid` | NULL |  | FK |
| 5 | `assignee_id` | 担当者 | `uuid` | NULL |  | FK |
| 6 | `status` | 状態 | `text` | NOT NULL |  |  |
| 7 | `created_by` | 作った人 | `uuid` | NULL |  | FK |
| 8 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 9 | `completed_at` | 完了日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_tasks_are_completed_when_done` | 検査 |  | `CHECK (((status = 'DONE'::text) = (completed_at IS NOT NULL)))` |
| `request_tasks_status_is_known` | 検査 |  | `CHECK ((status = ANY (ARRAY['TODO'::text, 'IN_PROGRESS'::text, 'DONE'::text])))` |
| `request_tasks_title_is_not_blank` | 検査 |  | `CHECK ((btrim(title) <> ''::text))` |
| `request_tasks_assignee_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (assignee_id) REFERENCES users(id)` |
| `request_tasks_created_by_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (created_by) REFERENCES users(id)` |
| `request_tasks_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_tasks_team_id_fkey` | 外部キー | [`teams`](platform.md#teams) [platform] | `FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE SET NULL (team_id)` |
| `request_tasks_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_tasks_assignee_id_idx` |  |  | `btree (assignee_id)` |
| `request_tasks_created_by_idx` |  |  | `btree (created_by)` |
| `request_tasks_pkey` | 一意 | 制約 | `btree (id)` |
| `request_tasks_request_id_idx` |  |  | `btree (request_id)` |
| `request_tasks_team_id_idx` |  |  | `btree (team_id)` |

#### request_assessments

論理名: 依頼の影響度と緊急度 / 主題領域: スタッフ用の項目とタスク / 作成したマイグレーション: `V83__create_request_assessments.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `impact` | 影響度 | `text` | NOT NULL |  |  |
| 3 | `urgency` | 緊急度 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_assessments_impact_is_known` | 検査 |  | `CHECK ((impact = ANY (ARRAY['HIGH'::text, 'MEDIUM'::text, 'LOW'::text])))` |
| `request_assessments_urgency_is_known` | 検査 |  | `CHECK ((urgency = ANY (ARRAY['HIGH'::text, 'MEDIUM'::text, 'LOW'::text])))` |
| `request_assessments_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_assessments_pkey` | 主キー |  | `PRIMARY KEY (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_assessments_pkey` | 一意 | 制約 | `btree (request_id)` |

### SLA の表

#### sla_metrics

論理名: SLA の指標 / 主題領域: SLA / 作成したマイグレーション: `V61__create_sla_metrics.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 指標 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK, UQ |
| 3 | `name` | 名前 | `text` | NOT NULL |  | UQ |
| 4 | `starts_on` | 開始の条件 | `text` | NOT NULL |  |  |
| 5 | `stops_on` | 停止の条件 | `text` | NOT NULL |  |  |
| 6 | `paused_in` | 一時停止するステータス分類 | `text[]` | NOT NULL | `'{}'::text[]` |  |
| 7 | `position` | 表示順 | `integer` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `sla_metrics_paused_in_is_known` | 検査 |  | `CHECK ((paused_in <@ ARRAY['WAITING_FOR_SUPPORT'::text, 'IN_PROGRESS'::text, 'WAITING_FOR_CUSTOMER'::text, 'WAITING_FOR_VENDOR'::text, 'RESOLVED'::text, 'CLOSED'::text]))` |
| `sla_metrics_starts_on_is_known` | 検査 |  | `CHECK ((starts_on = ANY (ARRAY['REQUEST_CREATED'::text, 'WORK_STARTED'::text])))` |
| `sla_metrics_stops_on_is_known` | 検査 |  | `CHECK ((stops_on = ANY (ARRAY['FIRST_REPLY'::text, 'WORK_STARTED'::text, 'RESOLVED'::text])))` |
| `sla_metrics_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `sla_metrics_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `sla_metrics_service_id_name_key` | 一意 |  | `UNIQUE (service_id, name)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `sla_metrics_pkey` | 一意 | 制約 | `btree (id)` |
| `sla_metrics_service_id_name_key` | 一意 | 制約 | `btree (service_id, name)` |

#### sla_metric_goals

論理名: SLA の指標の目標 / 主題領域: SLA / 作成したマイグレーション: `V61__create_sla_metrics.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `metric_id` | 指標 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `priority` | 優先度 | `text` | NOT NULL |  | PK |
| 3 | `target_minutes` | 目標の分 | `integer` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `sla_metric_goals_priority_is_known` | 検査 |  | `CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text])))` |
| `sla_metric_goals_target_fits` | 検査 |  | `CHECK (((target_minutes >= 1) AND (target_minutes <= 60000)))` |
| `sla_metric_goals_metric_id_fkey` | 外部キー | [`sla_metrics`](#sla_metrics) | `FOREIGN KEY (metric_id) REFERENCES sla_metrics(id) ON DELETE CASCADE` |
| `sla_metric_goals_pkey` | 主キー |  | `PRIMARY KEY (metric_id, priority)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `sla_metric_goals_pkey` | 一意 | 制約 | `btree (metric_id, priority)` |

#### request_type_sla_goals

論理名: リクエストタイプの SLA 目標 / 主題領域: SLA / 作成したマイグレーション: `V60__create_request_type_sla_goals.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_type_id` | リクエストタイプ | `uuid` | NOT NULL |  | FK, PK |
| 2 | `priority` | 優先度 | `text` | NOT NULL |  | PK |
| 3 | `target_minutes` | 目標の分 | `integer` | NOT NULL |  |  |
| 4 | `metric_id` | 指標 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_type_sla_goals_priority_is_known` | 検査 |  | `CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text])))` |
| `request_type_sla_goals_target_fits` | 検査 |  | `CHECK (((target_minutes >= 1) AND (target_minutes <= 60000)))` |
| `request_type_sla_goals_metric_id_fkey` | 外部キー | [`sla_metrics`](#sla_metrics) | `FOREIGN KEY (metric_id) REFERENCES sla_metrics(id) ON DELETE CASCADE` |
| `request_type_sla_goals_request_type_id_fkey` | 外部キー | [`request_types`](platform.md#request_types) [platform] | `FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE` |
| `request_type_sla_goals_pkey` | 主キー |  | `PRIMARY KEY (request_type_id, metric_id, priority)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_type_sla_goals_metric_id_idx` |  |  | `btree (metric_id)` |
| `request_type_sla_goals_pkey` | 一意 | 制約 | `btree (request_type_id, metric_id, priority)` |

#### plan_sla_calendars

論理名: プランの SLA を測る時間 / 主題領域: SLA / 作成したマイグレーション: `V96__apply_plan_service_levels.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `plan_id` | プラン | `uuid` | NOT NULL |  | FK, PK |
| 2 | `around_the_clock` | 24 時間 365 日 | `boolean` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `plan_sla_calendars_plan_id_fkey` | 外部キー | [`service_plans`](configuration.md#service_plans) [configuration] | `FOREIGN KEY (plan_id) REFERENCES service_plans(id) ON DELETE CASCADE` |
| `plan_sla_calendars_pkey` | 主キー |  | `PRIMARY KEY (plan_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `plan_sla_calendars_pkey` | 一意 | 制約 | `btree (plan_id)` |

#### plan_sla_goals

論理名: プランの SLA 目標 / 主題領域: SLA / 作成したマイグレーション: `V96__apply_plan_service_levels.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `plan_id` | プラン | `uuid` | NOT NULL |  | FK, PK |
| 2 | `priority` | 優先度 | `text` | NOT NULL |  | PK |
| 3 | `target_minutes` | 目標の分 | `integer` | NOT NULL |  |  |
| 4 | `metric_id` | 指標 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `plan_sla_goals_priority_is_known` | 検査 |  | `CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text])))` |
| `plan_sla_goals_target_fits` | 検査 |  | `CHECK (((target_minutes >= 1) AND (target_minutes <= 60000)))` |
| `plan_sla_goals_metric_id_fkey` | 外部キー | [`sla_metrics`](#sla_metrics) | `FOREIGN KEY (metric_id) REFERENCES sla_metrics(id) ON DELETE CASCADE` |
| `plan_sla_goals_plan_id_fkey` | 外部キー | [`service_plans`](configuration.md#service_plans) [configuration] | `FOREIGN KEY (plan_id) REFERENCES service_plans(id) ON DELETE CASCADE` |
| `plan_sla_goals_pkey` | 主キー |  | `PRIMARY KEY (plan_id, metric_id, priority)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `plan_sla_goals_metric_id_idx` |  |  | `btree (metric_id)` |
| `plan_sla_goals_pkey` | 一意 | 制約 | `btree (plan_id, metric_id, priority)` |

#### request_sla_results

論理名: 依頼の SLA の結果 / 主題領域: SLA / 作成したマイグレーション: `V139__keep_sla_results.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `metric_id` | 指標 | `uuid` | NOT NULL |  | PK |
| 3 | `metric_name` | 指標の名前 | `text` | NOT NULL |  |  |
| 4 | `goal_minutes` | 目標の分 | `integer` | NOT NULL |  |  |
| 5 | `elapsed_microseconds` | 経過時間 | `bigint` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_sla_results_elapsed_fits` | 検査 |  | `CHECK ((elapsed_microseconds >= 0))` |
| `request_sla_results_goal_fits` | 検査 |  | `CHECK (((goal_minutes >= 1) AND (goal_minutes <= 60000)))` |
| `request_sla_results_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_sla_results_pkey` | 主キー |  | `PRIMARY KEY (request_id, metric_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_sla_results_pkey` | 一意 | 制約 | `btree (request_id, metric_id)` |

### 依頼とほかの情報の結び付き の表

#### request_assets

論理名: 依頼の資産 / 主題領域: 依頼とほかの情報の結び付き / 作成したマイグレーション: `V20__create_assets.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `asset_id` | 資産 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_assets_asset_id_fkey` | 外部キー | [`assets`](configuration.md#assets) [configuration] | `FOREIGN KEY (asset_id) REFERENCES assets(id) ON DELETE CASCADE` |
| `request_assets_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_assets_pkey` | 主キー |  | `PRIMARY KEY (request_id, asset_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_assets_asset_id_idx` |  |  | `btree (asset_id)` |
| `request_assets_pkey` | 一意 | 制約 | `btree (request_id, asset_id)` |

#### request_articles

論理名: 依頼から作った記事 / 主題領域: 依頼とほかの情報の結び付き / 作成したマイグレーション: `V85__create_request_articles.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `article_id` | 記事 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_articles_article_id_fkey` | 外部キー | [`articles`](selfservice.md#articles) [selfservice] | `FOREIGN KEY (article_id) REFERENCES articles(id) ON DELETE CASCADE` |
| `request_articles_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_articles_pkey` | 主キー |  | `PRIMARY KEY (article_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_articles_pkey` | 一意 | 制約 | `btree (article_id)` |
| `request_articles_request_id_idx` |  |  | `btree (request_id)` |

### 対応の支援 の表

#### reply_templates

論理名: 返信の定型文 / 主題領域: 対応の支援 / 作成したマイグレーション: `V43__create_reply_templates.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 定型文 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK, UQ |
| 3 | `name` | 名前 | `text` | NOT NULL |  | UQ |
| 4 | `body` | 本文 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `reply_templates_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `reply_templates_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `reply_templates_service_id_name_key` | 一意 |  | `UNIQUE (service_id, name)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `reply_templates_pkey` | 一意 | 制約 | `btree (id)` |
| `reply_templates_service_id_name_key` | 一意 | 制約 | `btree (service_id, name)` |

#### saved_queue_filters

論理名: 保存フィルター / 主題領域: 対応の支援 / 作成したマイグレーション: `V10__create_saved_queue_filters.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | フィルター ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `owner_id` | 持ち主 | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `shared` | 共有 | `boolean` | NOT NULL |  |  |
| 5 | `service_keys` | サービスのキー | `text[]` | NOT NULL |  |  |
| 6 | `request_type_ids` | リクエストタイプ | `uuid[]` | NOT NULL |  |  |
| 7 | `statuses` | ステータス分類 | `text[]` | NOT NULL |  |  |
| 8 | `priorities` | 優先度 | `text[]` | NOT NULL |  |  |
| 9 | `assignee_me` | 自分が担当 | `boolean` | NOT NULL |  |  |
| 10 | `assignee_unassigned` | 未割り当て | `boolean` | NOT NULL |  |  |
| 11 | `assignee_ids` | 担当者 | `uuid[]` | NOT NULL |  |  |
| 12 | `sla` | SLA | `text` | NOT NULL |  |  |
| 13 | `work_categories` | 作業の分類 | `text[]` | NOT NULL | `'{}'::text[]` |  |
| 14 | `search_text` | 検索文字列 | `text` | NOT NULL | `''::text` |  |
| 15 | `labels` | ラベル | `text[]` | NOT NULL | `'{}'::text[]` |  |
| 16 | `reporter_text` | 報告者の文字列 | `text` | NOT NULL | `''::text` |  |
| 17 | `created_within_days` | 作成からの日数 | `integer` | NULL |  |  |
| 18 | `not_updated_for_days` | 更新のない日数 | `integer` | NULL |  |  |
| 19 | `queue_order` | 並び順 | `text` | NOT NULL | `'RECENTLY_UPDATED'::text` |  |
| 20 | `team_ids` | チーム | `uuid[]` | NOT NULL | `'{}'::uuid[]` |  |
| 21 | `organization_ids` | 報告者の組織 | `uuid[]` | NOT NULL | `'{}'::uuid[]` |  |
| 22 | `plan_ids` | プラン | `uuid[]` | NOT NULL | `'{}'::uuid[]` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `saved_queue_filters_created_within_days_check` | 検査 |  | `CHECK (((created_within_days >= 1) AND (created_within_days <= 365)))` |
| `saved_queue_filters_not_updated_for_days_check` | 検査 |  | `CHECK (((not_updated_for_days >= 1) AND (not_updated_for_days <= 365)))` |
| `saved_queue_filters_priorities_is_known` | 検査 |  | `CHECK ((priorities <@ ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text]))` |
| `saved_queue_filters_queue_order_is_known` | 検査 |  | `CHECK ((queue_order = ANY (ARRAY['RECENTLY_UPDATED'::text, 'LEAST_RECENTLY_UPDATED'::text, 'NEWEST'::text, 'OLDEST'::text, 'PRIORITY'::text, 'ORGANIZATION'::text])))` |
| `saved_queue_filters_sla_is_known` | 検査 |  | `CHECK ((sla = ANY (ARRAY['ANY'::text, 'AT_RISK'::text, 'BREACHED'::text])))` |
| `saved_queue_filters_statuses_is_known` | 検査 |  | `CHECK ((statuses <@ ARRAY['WAITING_FOR_SUPPORT'::text, 'IN_PROGRESS'::text, 'WAITING_FOR_CUSTOMER'::text, 'WAITING_FOR_VENDOR'::text, 'RESOLVED'::text, 'CLOSED'::text]))` |
| `saved_queue_filters_work_categories_is_known` | 検査 |  | `CHECK ((work_categories <@ ARRAY['SERVICE_REQUEST'::text, 'INCIDENT'::text, 'PROBLEM'::text, 'CHANGE'::text]))` |
| `saved_queue_filters_owner_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE` |
| `saved_queue_filters_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `saved_queue_filters_owner_name_key` | 一意 |  | `btree (owner_id, name)` |
| `saved_queue_filters_pkey` | 一意 | 制約 | `btree (id)` |

#### satisfaction_ratings

論理名: 満足度の評価 / 主題領域: 対応の支援 / 作成したマイグレーション: `V22__create_satisfaction_ratings.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `rating` | 評価 | `smallint` | NOT NULL |  |  |
| 3 | `comment` | コメント | `text` | NOT NULL | `''::text` |  |
| 4 | `rated_at` | 評価日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `satisfaction_ratings_rating_is_in_range` | 検査 |  | `CHECK (((rating >= 1) AND (rating <= 5)))` |
| `satisfaction_ratings_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `satisfaction_ratings_pkey` | 主キー |  | `PRIMARY KEY (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `satisfaction_ratings_pkey` | 一意 | 制約 | `btree (request_id)` |

### 配布ファイル の表

#### service_files

論理名: 配布ファイル / 主題領域: 配布ファイル / 作成したマイグレーション: `V129__add_service_files.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 配布ファイル ID | `uuid` | NOT NULL |  | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
| 3 | `title` | 題名 | `text` | NOT NULL |  |  |
| 4 | `file_name` | ファイル名 | `text` | NOT NULL |  |  |
| 5 | `content_type` | 種類 | `text` | NOT NULL |  |  |
| 6 | `size` | 大きさ | `integer` | NOT NULL |  |  |
| 7 | `content` | 中身 | `bytea` | NOT NULL |  |  |
| 8 | `audience` | 公開範囲 | `text` | NOT NULL |  |  |
| 9 | `state` | 状態 | `text` | NOT NULL |  |  |
| 10 | `approval_request_id` | 承認の依頼 | `uuid` | NULL |  | FK |
| 11 | `uploader_id` | 登録した人 | `uuid` | NOT NULL |  | FK |
| 12 | `uploaded_at` | 登録日時 | `timestamp with time zone` | NOT NULL | `clock_timestamp()` |  |
| 13 | `expires_at` | 公開の期限 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `service_files_audience_is_known` | 検査 |  | `CHECK ((audience = ANY (ARRAY['PUBLIC'::text, 'CONTRACTED'::text, 'CUSTOMERS'::text, 'STAFF'::text])))` |
| `service_files_size_check` | 検査 |  | `CHECK ((size > 0))` |
| `service_files_state_is_known` | 検査 |  | `CHECK ((state = ANY (ARRAY['AWAITING_APPROVAL'::text, 'PUBLISHED'::text, 'DECLINED'::text])))` |
| `service_files_title_check` | 検査 |  | `CHECK (((length(title) >= 1) AND (length(title) <= 200)))` |
| `service_files_approval_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (approval_request_id) REFERENCES service_requests(id) ON DELETE SET NULL` |
| `service_files_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `service_files_uploader_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (uploader_id) REFERENCES users(id)` |
| `service_files_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `service_files_approval_request_id_idx` |  |  | `btree (approval_request_id)` |
| `service_files_pkey` | 一意 | 制約 | `btree (id)` |
| `service_files_service_id_idx` |  |  | `btree (service_id)` |
| `service_files_uploader_id_idx` |  |  | `btree (uploader_id)` |

#### service_file_customers

論理名: 配布ファイルの顧客 / 主題領域: 配布ファイル / 作成したマイグレーション: `V129__add_service_files.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `file_id` | 配布ファイル | `uuid` | NOT NULL |  | FK |
| 2 | `company_id` | 顧客企業 | `uuid` | NULL |  | FK |
| 3 | `organization_id` | 組織 | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `service_file_customers_customer_is_one` | 検査 |  | `CHECK ((num_nonnulls(company_id, organization_id) = 1))` |
| `service_file_customers_company_id_fkey` | 外部キー | [`customer_companies`](platform.md#customer_companies) [platform] | `FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE` |
| `service_file_customers_file_id_fkey` | 外部キー | [`service_files`](#service_files) | `FOREIGN KEY (file_id) REFERENCES service_files(id) ON DELETE CASCADE` |
| `service_file_customers_organization_id_fkey` | 外部キー | [`organizations`](platform.md#organizations) [platform] | `FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `service_file_customers_company` |  |  | `btree (company_id)` |
| `service_file_customers_key` | 一意 |  | `btree (file_id, COALESCE(company_id, organization_id))` |
| `service_file_customers_organization` |  |  | `btree (organization_id)` |

### 保存期間と削除の保留 の表

#### retention_policies

論理名: データの保存期間 / 主題領域: 保存期間と削除の保留 / 作成したマイグレーション: `V143__add_retention.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 1 行目の印 | `boolean` | NOT NULL | `true` | PK |
| 2 | `request_years` | 依頼の保存年数 | `integer` | NOT NULL |  |  |
| 3 | `attachment_years` | 添付ファイルの保存年数 | `integer` | NOT NULL |  |  |
| 4 | `service_file_days` | 配布ファイルを残す日数 | `integer` | NOT NULL |  |  |
| 5 | `set_by` | 決めた人 | `uuid` | NOT NULL |  | FK |
| 6 | `ended_company_days` | 契約の終わった顧客企業のデータを残す日数 | `integer` | NOT NULL | `90` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `retention_policies_attachment_years_in_range` | 検査 |  | `CHECK (((attachment_years >= 1) AND (attachment_years <= request_years)))` |
| `retention_policies_ended_company_days_in_range` | 検査 |  | `CHECK (((ended_company_days >= 0) AND (ended_company_days <= 3650)))` |
| `retention_policies_has_one_row` | 検査 |  | `CHECK (id)` |
| `retention_policies_request_years_in_range` | 検査 |  | `CHECK (((request_years >= 1) AND (request_years <= 30)))` |
| `retention_policies_service_file_days_in_range` | 検査 |  | `CHECK (((service_file_days >= 0) AND (service_file_days <= 3650)))` |
| `retention_policies_set_by_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (set_by) REFERENCES users(id)` |
| `retention_policies_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `retention_policies_pkey` | 一意 | 制約 | `btree (id)` |
| `retention_policies_set_by_idx` |  |  | `btree (set_by)` |

#### legal_holds

論理名: 削除の保留 / 主題領域: 保存期間と削除の保留 / 作成したマイグレーション: `V143__add_retention.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 保留 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `company_id` | 顧客企業 | `uuid` | NULL |  | FK, UQ |
| 3 | `request_id` | 依頼 | `uuid` | NULL |  | FK, UQ |
| 4 | `placed_by` | 保留した人 | `uuid` | NOT NULL |  | FK |
| 5 | `placed_at` | 保留した日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `legal_holds_target_is_one` | 検査 |  | `CHECK ((num_nonnulls(company_id, request_id) = 1))` |
| `legal_holds_company_id_fkey` | 外部キー | [`customer_companies`](platform.md#customer_companies) [platform] | `FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE` |
| `legal_holds_placed_by_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (placed_by) REFERENCES users(id)` |
| `legal_holds_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `legal_holds_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `legal_holds_company_id_key` | 一意 |  | `UNIQUE (company_id)` |
| `legal_holds_request_id_key` | 一意 |  | `UNIQUE (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `legal_holds_company_id_key` | 一意 | 制約 | `btree (company_id)` |
| `legal_holds_pkey` | 一意 | 制約 | `btree (id)` |
| `legal_holds_placed_by_idx` |  |  | `btree (placed_by)` |
| `legal_holds_request_id_key` | 一意 | 制約 | `btree (request_id)` |

### 委託先 の表

#### vendors

論理名: 委託先 / 主題領域: 委託先 / 作成したマイグレーション: `V146__add_vendors.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 委託先 ID | `uuid` | NOT NULL |  | PK |
| 2 | `name` | 名前 | `text` | NOT NULL |  | UQ |
| 3 | `contact` | 連絡先 | `text` | NOT NULL | `''::text` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `vendors_contact_fits` | 検査 |  | `CHECK ((char_length(contact) <= 500))` |
| `vendors_name_fits` | 検査 |  | `CHECK (((char_length(name) >= 1) AND (char_length(name) <= 100)))` |
| `vendors_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `vendors_name_key` | 一意 |  | `UNIQUE (name)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `vendors_name_key` | 一意 | 制約 | `btree (name)` |
| `vendors_pkey` | 一意 | 制約 | `btree (id)` |

#### request_vendors

論理名: 依頼の委託先 / 主題領域: 委託先 / 作成したマイグレーション: `V146__add_vendors.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_id` | 依頼 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `vendor_id` | 委託先 | `uuid` | NOT NULL |  | FK |
| 3 | `reference` | 先方の問い合わせ番号 | `text` | NOT NULL | `''::text` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_vendors_reference_fits` | 検査 |  | `CHECK ((char_length(reference) <= 100))` |
| `request_vendors_request_id_fkey` | 外部キー | [`service_requests`](#service_requests) | `FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE` |
| `request_vendors_vendor_id_fkey` | 外部キー | [`vendors`](#vendors) | `FOREIGN KEY (vendor_id) REFERENCES vendors(id)` |
| `request_vendors_pkey` | 主キー |  | `PRIMARY KEY (request_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_vendors_pkey` | 一意 | 制約 | `btree (request_id)` |
| `request_vendors_vendor_id_idx` |  |  | `btree (vendor_id)` |

### 定期作業 の表

#### recurring_works

論理名: 定期作業 / 主題領域: 定期作業 / 作成したマイグレーション: `V147__add_recurring_works.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 定期作業 ID | `uuid` | NOT NULL |  | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
| 3 | `request_type_id` | リクエストタイプ | `uuid` | NOT NULL |  | FK |
| 4 | `summary` | 件名 | `text` | NOT NULL |  |  |
| 5 | `details` | 詳細 | `text` | NOT NULL | `''::text` |  |
| 6 | `reporter_id` | 報告者 | `uuid` | NOT NULL |  | FK |
| 7 | `priority` | 優先度 | `text` | NOT NULL |  |  |
| 8 | `frequency` | 繰り返し | `text` | NOT NULL |  |  |
| 9 | `weekday` | 曜日 | `text` | NULL |  |  |
| 10 | `month_day` | 日 | `smallint` | NULL |  |  |
| 11 | `interval_months` | 間隔 (か月) | `smallint` | NOT NULL | `1` |  |
| 12 | `time_of_day` | 時刻 | `time without time zone` | NOT NULL |  |  |
| 13 | `starts_on` | 開始日 | `date` | NOT NULL |  |  |
| 14 | `ends_on` | 終了日 | `date` | NULL |  |  |
| 15 | `holiday_policy` | 休みの日の扱い | `text` | NOT NULL |  |  |
| 16 | `enabled` | 有効 | `boolean` | NOT NULL | `true` |  |
| 17 | `next_run_at` | 次に作る日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `recurring_works_details_fit` | 検査 |  | `CHECK ((char_length(details) <= 10000))` |
| `recurring_works_ends_after_start` | 検査 |  | `CHECK ((ends_on >= starts_on))` |
| `recurring_works_frequency_is_known` | 検査 |  | `CHECK ((frequency = ANY (ARRAY['DAILY'::text, 'WEEKLY'::text, 'MONTHLY'::text])))` |
| `recurring_works_holiday_policy_is_known` | 検査 |  | `CHECK ((holiday_policy = ANY (ARRAY['KEEP'::text, 'SKIP'::text, 'BEFORE'::text, 'AFTER'::text])))` |
| `recurring_works_interval_fits` | 検査 |  | `CHECK (((interval_months >= 1) AND (interval_months <= 12)))` |
| `recurring_works_month_day_fits` | 検査 |  | `CHECK (((month_day >= 1) AND (month_day <= 31)))` |
| `recurring_works_month_day_only_monthly` | 検査 |  | `CHECK (((frequency = 'MONTHLY'::text) = (month_day IS NOT NULL)))` |
| `recurring_works_priority_is_known` | 検査 |  | `CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text])))` |
| `recurring_works_summary_fits` | 検査 |  | `CHECK (((char_length(summary) >= 1) AND (char_length(summary) <= 255)))` |
| `recurring_works_weekday_is_known` | 検査 |  | `CHECK ((weekday = ANY (ARRAY['MONDAY'::text, 'TUESDAY'::text, 'WEDNESDAY'::text, 'THURSDAY'::text, 'FRIDAY'::text, 'SATURDAY'::text, 'SUNDAY'::text])))` |
| `recurring_works_weekday_only_weekly` | 検査 |  | `CHECK (((frequency = 'WEEKLY'::text) = (weekday IS NOT NULL)))` |
| `recurring_works_reporter_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (reporter_id) REFERENCES users(id)` |
| `recurring_works_request_type_id_fkey` | 外部キー | [`request_types`](platform.md#request_types) [platform] | `FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE` |
| `recurring_works_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `recurring_works_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `recurring_works_next_run_at_idx` |  |  | `btree (next_run_at) WHERE enabled` |
| `recurring_works_pkey` | 一意 | 制約 | `btree (id)` |
| `recurring_works_reporter_id_idx` |  |  | `btree (reporter_id)` |
| `recurring_works_request_type_id_idx` |  |  | `btree (request_type_id)` |
| `recurring_works_service_id_idx` |  |  | `btree (service_id)` |
