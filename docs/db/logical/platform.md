# 論理設計書: 基盤

ほかのすべてのドメインが使う、利用者、顧客企業と組織、サービスプロジェクト、依頼タイプ、ワークフロー、チーム、営業時間と、サービスデスク全体の設定。バックエンドの `platform` グループの機能 (identity、organization、project、team、workflow、branding) が持つ。

表の型、制約、索引は [物理設計書](../physical/platform.md) にある。サービスデスク全体の方針とドメインの一覧は [DB の設計書](../README.md) にある。

## 利用者と組織

サインインする人と、お客様の所属する顧客企業と組織を表す。利用者の役割はお客様 (`CUSTOMER`)・エージェント (`AGENT`)・管理者 (`ADMIN`) の 3 つ。サービスデスク全体の設定もここに置く。

```mermaid
erDiagram
    users["利用者"]
    password_setup_tokens["パスワード設定トークン"]
    api_tokens["API トークン"]
    customer_companies["顧客企業"]
    organizations["組織"]
    organization_members["組織のメンバー"]
    sign_up_settings["お客様の登録の設定"]
    branding["サービスデスクの設定"]
    logos["ロゴ"]
    users ||--o{ api_tokens : "利用者"
    organizations ||--o{ organization_members : "組織"
    users ||--o{ organization_members : "利用者"
    customer_companies ||--o{ organizations : "顧客企業"
    users ||--o{ password_setup_tokens : "利用者"
```

### 利用者 (`users`)

サインインする人。お客様・エージェント・管理者のいずれか。退職などで使わなくなった利用者は削除せず無効にする。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 利用者 ID | `id` | |
| メールアドレス | `email` | サインインに使う。小文字で持ち、一意 |
| 表示名 | `display_name` | |
| パスワードのハッシュ | `password_hash` | 招待されてまだパスワードを決めていない利用者は空 |
| 役割 | `role` | `CUSTOMER`・`AGENT`・`ADMIN` |
| 作成日時 | `created_at` | |
| 無効にした日時 | `deactivated_at` | 空なら有効。無効の利用者はサインインできない |

### パスワード設定トークン (`password_setup_tokens`)

招待やパスワードの再設定のメールに入れる一度きりのトークン。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| トークンのハッシュ | `token_hash` | |
| 利用者 | `user_id` | パスワードを設定する利用者 |
| 有効期限 | `expires_at` | |

### API トークン (`api_tokens`)

利用者が REST API を使うためのトークン。利用者が自分で発行し、取り消す。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| API トークン ID | `id` | |
| 利用者 | `user_id` | トークンの持ち主。このトークンでの操作は持ち主の権限で行う |
| 名前 | `name` | 用途を見分けるための名前 |
| トークンのハッシュ | `token_hash` | 一意 |
| 作成日時 | `created_at` | |
| 最後に使った日時 | `last_used_at` | 一度も使っていなければ空 |

### 顧客企業 (`customer_companies`)

サービスを提供する相手の会社。組織 (拠点や部署) をまとめる。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 顧客企業 ID | `id` | |
| 企業名 | `name` | 大文字と小文字を区別せずに一意 |

### 組織 (`organizations`)

顧客企業の拠点や部署。お客様が所属する。組織のメンバーは、組織に共有された依頼を見られる。ほかの組織の依頼は見られない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 組織 ID | `id` | |
| 組織名 | `name` | 大文字と小文字を区別せずに一意 (ほかの顧客企業の組織とも重ならない) |
| 顧客企業 | `company_id` | 組織はちょうど 1 つの顧客企業に属する。組織のある顧客企業は消せない |
| 作成日時 | `created_at` | |

### 組織のメンバー (`organization_members`)

組織と利用者の多対多の関連。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 組織 | `organization_id` | |
| 利用者 | `user_id` | |

### お客様の登録の設定 (`sign_up_settings`)

お客様が自分でアカウントを作れるかの設定。全体で 0 か 1 件。行が無いときは受け付けない扱い。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 行の印 | `id` | 常に真。1 件だけにするための主キー |
| お客様の自己登録 | `customer_sign_up` | お客様が自分でアカウントを作れるか |

### サービスデスクの設定 (`branding`)

管理者が決めるサービスデスクの名前。全体でちょうど 1 件。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 行の印 | `id` | 常に真。1 件だけにするための主キー |
| 名前 | `name` | 画面の左上、サインインの画面、送信するメールの差出人に表示する。空にはできない |

### ロゴ (`logos`)

管理者が決めるロゴの画像。全体で 0 か 1 件。画像の形式は中身から判定する。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 行の印 | `id` | 常に真。1 件だけにするための主キー |
| 画像 | `image` | PNG・JPEG・GIF・WebP |
| 更新日時 | `updated_at` | 画面が画像を読み直すために使う |

## サービスプロジェクト

依頼を受け付けて対応する単位。プロジェクトごとにポータル、依頼タイプ、ワークフロー、SLA などを持つ。

```mermaid
erDiagram
    service_projects["サービスプロジェクト"]
    project_agents["プロジェクトのエージェント"]
    users["利用者"]
    service_projects ||--o{ project_agents : "プロジェクト"
    users ||--o{ project_agents : "エージェント"
```

### サービスプロジェクト (`service_projects`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト ID | `id` | |
| キー | `key` | 依頼の番号の前に付ける英大文字と数字 (2-10 文字)。一意 |
| 名前 | `name` | |
| 説明 | `description` | |
| 作成日時 | `created_at` | |
| 依頼の採番カウンター | `request_counter` | 最後に採番した依頼の番号 |
| ポータルの挨拶文 | `portal_greeting` | お客様のポータルの先頭に出す文 |
| ポータルの色 | `portal_color` | ポータルのテーマ色 |
| ポータルの利用範囲 | `portal_access` | `EVERYONE` (すべてのお客様) か `CONTRACTED` (扱うサービスの契約が有効なお客様だけ) |
| エージェントの利用範囲 | `agent_access` | `ALL_AGENTS` (すべてのエージェント) か `LISTED` (指定したエージェントだけ) |

### プロジェクトのエージェント (`project_agents`)

エージェントの利用範囲が `LISTED` のプロジェクトで、扱ってよいエージェント。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
| エージェント | `user_id` | |

## 依頼タイプとフィールド

お客様がポータルで選ぶ依頼の種類と、その入力項目。

```mermaid
erDiagram
    request_types["依頼タイプ"]
    request_type_fields["依頼タイプのフィールド"]
    service_projects["サービスプロジェクト"]
    request_types ||--o{ request_type_fields : "依頼タイプ"
    service_projects ||--o{ request_types : "プロジェクト"
```

### 依頼タイプ (`request_types`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼タイプ ID | `id` | |
| プロジェクト | `project_id` | |
| 名前 | `name` | プロジェクトの中で一意 |
| 説明 | `description` | |
| 表示順 | `position` | |
| 作業の分類 | `work_category` | `SERVICE_REQUEST`・`INCIDENT`・`PROBLEM`・`CHANGE`。この依頼タイプで作った依頼の分類になる |
| グループ名 | `group_name` | ポータルで依頼タイプをまとめて見せる見出し。空ならグループなし |
| 標準の変更 | `standard_change` | 事前に承認済みの変更。この依頼タイプの依頼は、ワークフローの承認の手順で承認を待たずに進む。作業の分類が `CHANGE` のときだけ真にできる |

### 依頼タイプのフィールド (`request_type_fields`)

お客様が依頼を出すときに入力する項目。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| フィールド ID | `id` | |
| 依頼タイプ | `request_type_id` | |
| ラベル | `label` | |
| 種類 | `kind` | 短いテキスト・長いテキスト・単一選択・複数選択・日付・数値・チェックボックス・利用者 |
| 必須 | `required` | |
| 選択肢 | `options` | 単一選択と複数選択だけが持つ |
| 表示順 | `position` | |
| 表示条件のフィールド | `shown_when_position` | このフィールドを出す条件にする、前にあるフィールドの表示順。空なら常に出す |
| 表示条件の選択肢 | `shown_when_option` | 条件のフィールドでこの選択肢が選ばれたときだけ出す |

## ワークフロー

プロジェクトごとの依頼のステータスと、ステータス間の遷移。承認が必要なステータスには承認者を決める。依頼ごとの承認の進み具合は [サービスデスク](servicedesk.md) にある。

```mermaid
erDiagram
    workflow_statuses["ステータス"]
    workflow_transitions["ステータスの遷移"]
    workflow_status_approvers["ステータスの承認者"]
    users["利用者"]
    service_projects["サービスプロジェクト"]
    workflow_statuses ||--o{ workflow_status_approvers : "ステータス"
    users ||--o{ workflow_status_approvers : "承認者"
    workflow_statuses |o--o{ workflow_statuses : "承認したときのステータス"
    workflow_statuses |o--o{ workflow_statuses : "却下したときのステータス"
    service_projects ||--o{ workflow_statuses : "プロジェクト"
    workflow_statuses ||--o{ workflow_transitions : "遷移元"
    workflow_statuses ||--o{ workflow_transitions : "遷移先"
```

### ステータス (`workflow_statuses`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| ステータス ID | `id` | |
| プロジェクト | `project_id` | |
| 名前 | `name` | プロジェクトの中で大文字と小文字を区別せずに一意 |
| 分類 | `category` | `WAITING_FOR_SUPPORT`・`IN_PROGRESS`・`WAITING_FOR_CUSTOMER`・`RESOLVED`・`CLOSED`。SLA やキューの絞り込みはこの分類で判断する |
| 表示順 | `position` | |
| 初期ステータス | `initial` | 依頼を作ったときのステータス。プロジェクトに 1 つだけで、分類は `WAITING_FOR_SUPPORT` |
| 承認したときのステータス | `approved_status_id` | 承認が必要なステータスだけが持つ。同じプロジェクトの別のステータス |
| 却下したときのステータス | `declined_status_id` | 承認したときのステータスと必ず組で持つ |
| 承認の対象 | `approval_scope` | `EVERY_REQUEST` (すべての依頼) か `HIGH_RISK_CHANGES` (リスクが高い変更だけ) |
| 必要な承認の数 | `approvals_needed` | 1 から承認者の人数まで。承認を求めないステータスは 1 |

### ステータスの遷移 (`workflow_transitions`)

あるステータスから移ってよいステータス。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | 遷移元と遷移先が同じプロジェクトであることを保証する |
| 遷移元 | `from_status_id` | |
| 遷移先 | `to_status_id` | 遷移元と異なる |

### ステータスの承認者 (`workflow_status_approvers`)

承認が必要なステータスで、承認を求める利用者。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| ステータス | `status_id` | |
| 承認者 | `user_id` | |

## チーム

プロジェクトの中でエージェントをまとめ、依頼を割り当てる単位。

```mermaid
erDiagram
    teams["チーム"]
    team_members["チームのメンバー"]
    request_type_teams["依頼タイプの担当チーム"]
    request_types["依頼タイプ"]
    users["利用者"]
    service_projects["サービスプロジェクト"]
    request_types ||--o| request_type_teams : "依頼タイプ"
    teams ||--o{ request_type_teams : "チーム"
    teams ||--o{ team_members : "チーム"
    users ||--o{ team_members : "メンバー"
    users |o--o{ teams : "最後に割り当てた人"
    service_projects ||--o{ teams : "プロジェクト"
```

### チーム (`teams`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| チーム ID | `id` | |
| プロジェクト | `project_id` | |
| 名前 | `name` | プロジェクトの中で一意 |
| 割り当て方 | `assignment` | `MANUAL` (手動)・`ROUND_ROBIN` (順番)・`FEWEST_OPEN` (未解決が最も少ない人) |
| 最後に割り当てた人 | `last_assigned_id` | 順番の割り当てで次の人を決めるのに使う |

### チームのメンバー (`team_members`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| チーム | `team_id` | |
| メンバー | `user_id` | |

### 依頼タイプの担当チーム (`request_type_teams`)

その依頼タイプで作った依頼を自動で割り当てるチーム。依頼タイプごとに 1 つまで。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼タイプ | `request_type_id` | |
| チーム | `team_id` | |

## 営業時間

SLA の時間は営業時間だけを数える。営業時間はプロジェクトの営業カレンダーで決まる。SLA の目標は [サービスデスク](servicedesk.md) にある。

```mermaid
erDiagram
    project_calendars["営業カレンダー"]
    project_working_hours["営業時間"]
    project_holidays["祝日"]
    service_projects["サービスプロジェクト"]
    service_projects ||--o| project_calendars : "プロジェクト"
    project_calendars ||--o{ project_holidays : "プロジェクト"
    project_calendars ||--o{ project_working_hours : "プロジェクト"
```

### 営業カレンダー (`project_calendars`)

プロジェクトごとに 1 つ。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
| タイムゾーン | `time_zone` | 営業時間と祝日を解釈するタイムゾーン (`Asia/Tokyo` など) |

### 営業時間 (`project_working_hours`)

曜日ごとの営業時間。行のない曜日は休み。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
| 曜日 | `day_of_week` | `MONDAY` から `SUNDAY` |
| 開始時刻 | `start_time` | |
| 終了時刻 | `end_time` | 開始時刻より後 |

### 祝日 (`project_holidays`)

営業時間に数えない日。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
| 日付 | `date` | |
| 名前 | `name` | |

## 受付チャネルの設定

ポータル以外から依頼を受け付ける窓口の、プロジェクトごとの設定。メールと Webhook がある。受け付けた記録は [自動化と連携](integration.md) にある。

```mermaid
erDiagram
    project_email_channels["メールの受付窓口"]
    request_webhooks["依頼の Webhook"]
    service_projects["サービスプロジェクト"]
    request_types["依頼タイプ"]
    users["利用者"]
    service_projects ||--o| project_email_channels : "プロジェクト"
    request_types ||--o| project_email_channels : "依頼タイプ"
    service_projects ||--o{ request_webhooks : "プロジェクト"
    users ||--o{ request_webhooks : "報告者"
    request_types ||--o{ request_webhooks : "依頼タイプ"
```

### メールの受付窓口 (`project_email_channels`)

プロジェクトごとに 1 つまで。このアドレスに届いたメールから、決めた依頼タイプの依頼を作る。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
| アドレス | `address` | 小文字で持ち、一意 |
| 依頼タイプ | `request_type_id` | 同じプロジェクトの依頼タイプ |

### 依頼の Webhook (`request_webhooks`)

外部のシステムから HTTP で依頼を作る窓口。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| Webhook ID | `id` | |
| プロジェクト | `project_id` | |
| 依頼タイプ | `request_type_id` | 同じプロジェクトの依頼タイプ |
| 名前 | `name` | |
| トークンのハッシュ | `token_hash` | 一意 |
| 報告者 | `reporter_id` | 作った依頼の報告者にする利用者 |
| 作成日時 | `created_at` | |
| 最後に受け付けた日時 | `last_received_at` | |
