# 論理設計書

my-itsm が保存するデータを、実体 (エンティティ)・属性・関連として説明する。列の型、制約、索引は [物理設計書](physical-design.md) にある。

この文書の実体と属性は、マイグレーションを適用した DB の表と列に 1 対 1 で対応する。`node scripts/check-db-docs.mjs` (CI でも実行) は、表や列に対応する実体や属性がないとき、ないものを書いたときに失敗する。各主題領域の ER 図は `node scripts/check-db-docs.mjs --write` が生成するので、手で編集しない。それ以外の文章は手で書く。

## 共通の方針

- **テナント**: 1 つの DB に複数の組織 (テナント) のデータを持つ。テナント以外のすべての実体は属性「テナント」(`tenant_id`) を持ち、各実体の属性の表には書かない。接続ごとに設定するテナント (`app.tenant_id`) の行だけを読み書きでき (行レベルセキュリティ)、新しい行のテナントは設定から既定で入る。ほかの実体への参照は (ID, テナント) の組で、別のテナントのものを指せない。名前などの一意性もテナントの中で判定する。ただし、受信トークンとパスワード設定トークンのハッシュは、どのテナント宛てかを決めるために全体で一意にする。メールの受付アドレスはテナントの中で一意で、テナントごとのドメイン (`<スラッグ>.<受信のドメイン>`) で終わるものに限り、宛先のドメインでテナントを決める。
- **サービスアカウント**: テナントの中を、拠点や部門ごとのサービスアカウントで分ける。依頼・資産・組織・アラートは属性「サービスアカウント」(`service_account_id`) を持ち、依頼のコメントや組織のメンバーなど、それらに付く実体は親に従う。接続ごとに設定する見えるサービスアカウント (`app.service_accounts`、すべてなら `all`) のものだけを読み書きでき (行レベルセキュリティ)、設定がなければ何も見えない。新しい行のサービスアカウントは既定値を持たず、アプリが作成先を明示して入れる。プロジェクトや記事などの設定はサービスアカウントで分けず、テナントで共通にする。どの表がどちらかは `ServiceAccountSchemaTest` が検査する。
- **識別子**: 実体の ID は UUID (v7) で、DB が `uuidv7()` で採番する。時刻順に並ぶので、作成順の並べ替えにも使える。依頼の番号 (`SD-12` の `12`) は利用者に見せる別の識別子で、プロジェクトごとの連番。
- **時刻**: 時刻はタイムゾーン付き (`timestamptz`) で持つ。営業時間や祝日など、プロジェクトのタイムゾーンで解釈する値だけはタイムゾーンなしの時刻・日付で持つ。
- **決まった値**: 状態や種類などの決まった値は、英大文字の文字列で持ち、名前が `_is_known` で終わる検査制約で値を限る。値の一覧はバックエンドの enum と一致する (`DatabaseSchemaTest` が検査する)。
- **関連の削除**: 親の実体を消すと消えるべき子 (プロジェクトの設定、依頼のコメントなど) は親と一緒に消える (`ON DELETE CASCADE`)。参照が消えても残すべき記録 (依頼の依頼タイプ、アラートの依頼など) は参照を空にする (`ON DELETE SET NULL`)。利用者は無効化して残すので、利用者を参照する記録は原則として利用者と一緒には消えない。
- **同じプロジェクトの中の参照**: 依頼のステータスや依頼タイプ、ワークフローの遷移などは、(ID, プロジェクト) の組を参照して、別のプロジェクトのものを指せないようにする。
- **一意性**: 名前の重複を許さないもの (組織名、サービス名など) は、大文字と小文字を区別せずに一意にする。
- **秘密の値**: パスワード、API トークン、Webhook や連携のトークンはハッシュだけを持つ。

## 主題領域

| 主題領域 | 内容 |
| --- | --- |
| テナント | サービスデスクを使う組織の単位 |
| サービスアカウント | テナントの中で見える範囲を分ける単位と、拠点・部門・所属 |
| 利用者と組織 | 利用者、組織、サインインとトークン、サイト全体の設定 |
| サービスプロジェクト | プロジェクト、ポータルとエージェントの利用範囲、お知らせ |
| 依頼タイプとフィールド | 依頼の受付窓口の定義と、お客様・エージェントが入力する項目 |
| ワークフローと承認 | ステータス、遷移、承認者と承認の進み具合 |
| 依頼 | 依頼と、その履歴・コメント・添付・関係者・ラベル・関連・作業時間など |
| チーム | チーム、メンバー、依頼タイプごとの担当チーム |
| 営業時間と SLA | 営業カレンダー、SLA の目標と指標 |
| 受付チャネル | メールと Webhook による依頼の受付 |
| お客様への連絡と定型文 | お客様への通知メールのひな形と、エージェントの返信の定型文 |
| 自動化 | 自動化のルールと実行の記録 |
| ナレッジベース | 記事、評価、サムネイル |
| 資産とサービス | 資産の種類と資産、サービスカタログ、依頼との結び付き |
| アラートとオンコール | 監視の連携、アラート、エスカレーション、オンコールの当番 |
| キューの保存フィルター | エージェントが保存したキューの絞り込み条件 |
| 監査ログ | 管理者の設定変更の記録 |

## テナント

サービスデスクを使う組織の単位。運営者を除くすべての実体は、どれか 1 つのテナントに属する。

```mermaid
erDiagram
    tenants["テナント"]
    tenant_logos["テナントのロゴ"]
    operators["運営者"]
```

### テナント (`tenants`)

データを分ける単位。アプリの接続はテナントを読めるが、直接は足したり変えたりできず、作成・名前の変更・状態の変更・削除は関数 (`create_tenant`、`rename_current_tenant`、`set_tenant_status`、`delete_tenant`) だけで行う。名前の変更は、接続に設定したテナントだけを変える。削除は停止中のテナントだけで、`tenant_id` を持つすべての表からそのテナントの行を消してから、テナントを消す。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| テナント ID | `id` | |
| スラッグ | `slug` | URL でテナントを表す英小文字・数字・ハイフンの名前。全体で一意 |
| 名前 | `name` | サービスデスクの名前。画面とメールの差出人に表示する。空にはできない |
| 状態 | `status` | 利用中 (`ACTIVE`) か停止中 (`SUSPENDED`)。停止中のテナントは URL・メール・定期処理から見えない |
| 作成日時 | `created_at` | |

### テナントのロゴ (`tenant_logos`)

テナントの管理者が決めるロゴの画像。テナントごとに 0 か 1 件で、テナントが主キー。画像の形式は中身から判定する。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 画像 | `image` | PNG・JPEG・GIF・WebP |
| 更新日時 | `updated_at` | 画面が画像を読み直すために使う |

### 運営者 (`operators`)

テナントを作り、止める、サービスデスクを提供する側の担当者。どのテナントにも属さない (`tenant_id` を持たない)。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 運営者 ID | `id` | |
| メールアドレス | `email` | 小文字で持ち、全体で一意 |
| 表示名 | `display_name` | |
| パスワードのハッシュ | `password_hash` | |

## サービスアカウント

テナントの中で、依頼・資産・組織・アラートを見られる範囲を分ける単位。利用者は所属したサービスアカウントのものだけを見られる。

```mermaid
erDiagram
    sites["拠点"]
    departments["部門"]
    service_accounts["サービスアカウント"]
    service_account_members["サービスアカウントの所属"]
    users["利用者"]
    service_accounts ||--o{ service_account_members : "サービスアカウント"
    users ||--o{ service_account_members : "利用者"
    departments |o--o{ service_accounts : "部門"
    sites |o--o{ service_accounts : "拠点"
```

### 拠点 (`sites`)

東京・大阪など、サービスアカウントを分ける場所。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 拠点 ID | `id` | |
| 拠点名 | `name` | 大文字と小文字を区別せずに一意 |

### 部門 (`departments`)

情報システム部など、サービスアカウントを分ける組織の単位。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 部門 ID | `id` | |
| 部門名 | `name` | 大文字と小文字を区別せずに一意 |

### サービスアカウント (`service_accounts`)

見える範囲の単位。拠点と部門の組み合わせ (どちらも空でもよい) ごとに 1 つまで。テナントには既定のサービスアカウントがちょうど 1 つあり、テナントを足すと作られる。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| サービスアカウント ID | `id` | |
| 名前 | `name` | 大文字と小文字を区別せずに一意 |
| 拠点 | `site_id` | 空でもよい。サービスアカウントのある拠点は消せない |
| 部門 | `department_id` | 空でもよい。サービスアカウントのある部門は消せない |
| 既定 | `is_default` | 新しい利用者が自動で所属する。消せない |

### サービスアカウントの所属 (`service_account_members`)

サービスアカウントと利用者の多対多の関連。利用者を足すと既定のサービスアカウントに所属する。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| サービスアカウント | `service_account_id` | サービスアカウントを消すと消える |
| 利用者 | `user_id` | |

## 利用者と組織

サインインする人と、お客様の所属する組織を表す。利用者の役割はお客様 (`CUSTOMER`)・エージェント (`AGENT`)・管理者 (`ADMIN`) の 3 つ。

```mermaid
erDiagram
    users["利用者"]
    password_setup_tokens["パスワード設定トークン"]
    api_tokens["API トークン"]
    organizations["組織"]
    organization_members["組織のメンバー"]
    sign_up_settings["お客様の登録の設定"]
    service_accounts["サービスアカウント"]
    users ||--o{ api_tokens : "利用者"
    organizations ||--o{ organization_members : "組織"
    users ||--o{ organization_members : "利用者"
    service_accounts ||--o{ organizations : "サービスアカウント"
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

### 組織 (`organizations`)

お客様の所属する会社や部署。組織のメンバーは、組織に共有された依頼を見られる。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 組織 ID | `id` | |
| サービスアカウント | `service_account_id` | |
| 組織名 | `name` | サービスアカウントの中で、大文字と小文字を区別せずに一意 |
| 作成日時 | `created_at` | |

### 組織のメンバー (`organization_members`)

組織と利用者の多対多の関連。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 組織 | `organization_id` | |
| 利用者 | `user_id` | |

### お客様の登録の設定 (`sign_up_settings`)

お客様が自分でアカウントを作れるかの、テナントごとの設定。テナントが主キーなので、1 つのテナントに 2 件はできない。行が無いテナントは受け付けない扱い。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| お客様の自己登録 | `customer_sign_up` | お客様が自分でアカウントを作れるか |

## サービスプロジェクト

依頼を受け付けて対応する単位。プロジェクトごとにポータル、依頼タイプ、ワークフロー、SLA などを持つ。

```mermaid
erDiagram
    service_projects["サービスプロジェクト"]
    project_agents["プロジェクトのエージェント"]
    project_portal_customers["ポータルに招待したお客様"]
    project_portal_organizations["ポータルに招待した組織"]
    announcements["お知らせ"]
    users["利用者"]
    organizations["組織"]
    service_projects |o--o{ announcements : "プロジェクト"
    service_projects ||--o{ project_agents : "プロジェクト"
    users ||--o{ project_agents : "エージェント"
    service_projects ||--o{ project_portal_customers : "プロジェクト"
    users ||--o{ project_portal_customers : "お客様"
    organizations ||--o{ project_portal_organizations : "組織"
    service_projects ||--o{ project_portal_organizations : "プロジェクト"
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
| ポータルの利用範囲 | `portal_access` | `EVERYONE` (すべてのお客様) か `INVITED` (招待したお客様と組織だけ) |
| エージェントの利用範囲 | `agent_access` | `ALL_AGENTS` (すべてのエージェント) か `LISTED` (指定したエージェントだけ) |

### プロジェクトのエージェント (`project_agents`)

エージェントの利用範囲が `LISTED` のプロジェクトで、扱ってよいエージェント。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
| エージェント | `user_id` | |

### ポータルに招待したお客様 (`project_portal_customers`)

ポータルの利用範囲が `INVITED` のプロジェクトで、ポータルを使えるお客様。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
| お客様 | `user_id` | |

### ポータルに招待した組織 (`project_portal_organizations`)

ポータルの利用範囲が `INVITED` のプロジェクトで、メンバー全員がポータルを使える組織。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
| 組織 | `organization_id` | |

### お知らせ (`announcements`)

ポータルやヘルプセンターに期間を決めて出すお知らせ。プロジェクトを決めないものはすべてのポータルに出る。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| お知らせ ID | `id` | |
| プロジェクト | `project_id` | 空ならサイト全体 |
| 題名 | `title` | |
| 本文 | `body` | |
| 種類 | `tone` | `INFO` (お知らせ)・`MAINTENANCE` (保守)・`OUTAGE` (障害) |
| 表示の開始日時 | `starts_at` | |
| 表示の終了日時 | `ends_at` | 空なら終わりなし。開始より後 |

## 依頼タイプとフィールド

お客様がポータルで選ぶ依頼の種類と、その入力項目。エージェントだけが見る項目 (エージェント用フィールド) もここで定義する。

```mermaid
erDiagram
    request_types["依頼タイプ"]
    request_type_fields["依頼タイプのフィールド"]
    request_type_tasks["依頼タイプのタスクのひな形"]
    staff_fields["エージェント用フィールド"]
    teams["チーム"]
    service_projects["サービスプロジェクト"]
    request_types ||--o{ request_type_fields : "依頼タイプ"
    request_types ||--o{ request_type_tasks : "依頼タイプ"
    teams |o--o{ request_type_tasks : "チーム"
    service_projects ||--o{ request_types : "プロジェクト"
    service_projects ||--o{ staff_fields : "プロジェクト"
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

### 依頼タイプのタスクのひな形 (`request_type_tasks`)

依頼タイプの依頼が作られたときに、自動で作る依頼のタスク。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| ひな形 ID | `id` | |
| 依頼タイプ | `request_type_id` | 依頼タイプを消すと一緒に消える |
| 表示順 | `position` | 依頼タイプの中で一意。この順にタスクを作る |
| タイトル | `title` | 200 文字まで |
| チーム | `team_id` | 依頼タイプと同じプロジェクトのチーム。チームを消すと空になる |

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

## ワークフローと承認

プロジェクトごとの依頼のステータスと、ステータス間の遷移。承認が必要なステータスでは、承認者が承認か却下を決めると次のステータスへ進む。

```mermaid
erDiagram
    workflow_statuses["ステータス"]
    workflow_transitions["ステータスの遷移"]
    workflow_status_approvers["ステータスの承認者"]
    request_approvals["依頼の承認"]
    request_approval_approvers["依頼の承認者"]
    users["利用者"]
    service_requests["依頼"]
    service_projects["サービスプロジェクト"]
    request_approvals ||--o{ request_approval_approvers : "承認"
    users ||--o{ request_approval_approvers : "承認者"
    workflow_statuses ||--o{ request_approvals : "承認したときのステータス"
    workflow_statuses ||--o{ request_approvals : "却下したときのステータス"
    service_requests ||--o| request_approvals : "依頼"
    workflow_statuses ||--o{ request_approvals : "承認を待つステータス"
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

## 依頼

お客様やエージェントが出した依頼と、その対応の記録。

```mermaid
erDiagram
    service_requests["依頼"]
    request_activity["依頼の履歴"]
    activity_mentions["メンション"]
    attachments["添付ファイル"]
    request_participants["依頼の関係者"]
    request_labels["依頼のラベル"]
    request_links["依頼の関連"]
    staff_field_values["エージェント用フィールドの値"]
    work_logs["作業時間"]
    request_tasks["依頼のタスク"]
    request_assessments["依頼の影響度と緊急度"]
    satisfaction_ratings["満足度の評価"]
    major_incidents["重大インシデント"]
    problem_records["問題の記録"]
    change_records["変更の記録"]
    users["利用者"]
    teams["チーム"]
    service_projects["サービスプロジェクト"]
    request_types["依頼タイプ"]
    service_accounts["サービスアカウント"]
    organizations["組織"]
    workflow_statuses["ステータス"]
    staff_fields["エージェント用フィールド"]
    request_activity ||--o{ activity_mentions : "コメント"
    users ||--o{ activity_mentions : "利用者"
    request_activity |o--o{ attachments : "コメント"
    service_requests |o--o{ attachments : "依頼"
    users ||--o{ attachments : "アップロードした人"
    service_requests ||--o| change_records : "依頼"
    users ||--o{ major_incidents : "宣言した人"
    service_requests ||--o| major_incidents : "依頼"
    users |o--o{ major_incidents : "振り返った人"
    service_requests |o--o{ problem_records : "恒久対策の変更"
    service_requests ||--o| problem_records : "依頼"
    users |o--o{ request_activity : "操作した人"
    users |o--o{ request_activity : "変更前の利用者"
    service_requests ||--o{ request_activity : "依頼"
    users |o--o{ request_activity : "変更後の利用者"
    service_requests ||--o| request_assessments : "依頼"
    service_requests ||--o{ request_labels : "依頼"
    service_requests ||--o{ request_links : "関連元の依頼"
    service_requests ||--o{ request_links : "関連先の依頼"
    service_requests ||--o{ request_participants : "依頼"
    users ||--o{ request_participants : "関係者"
    users |o--o{ request_tasks : "担当者"
    users |o--o{ request_tasks : "作った人"
    service_requests ||--o{ request_tasks : "依頼"
    teams |o--o{ request_tasks : "チーム"
    service_requests ||--o| satisfaction_ratings : "依頼"
    users |o--o{ service_requests : "担当者"
    service_requests |o--o{ service_requests : "原因の問題"
    service_projects ||--o{ service_requests : "プロジェクト"
    users ||--o{ service_requests : "報告者"
    request_types |o--o{ service_requests : "依頼タイプ"
    service_accounts ||--o{ service_requests : "サービスアカウント"
    organizations |o--o{ service_requests : "共有先の組織"
    workflow_statuses ||--o{ service_requests : "ステータス"
    teams |o--o{ service_requests : "担当チーム"
    staff_fields ||--o{ staff_field_values : "フィールド"
    service_requests ||--o{ staff_field_values : "依頼"
    users ||--o{ work_logs : "記録した人"
    service_requests ||--o{ work_logs : "依頼"
```

### 依頼 (`service_requests`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 ID | `id` | |
| サービスアカウント | `service_account_id` | 依頼を作ったときの作成先。見える人を決める |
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

### エージェント用フィールドの値 (`staff_field_values`)

依頼ごとのエージェント用フィールドの値。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| フィールド | `field_id` | |
| 値 | `value` | フィールドの種類に応じた文字列 |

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

### 満足度の評価 (`satisfaction_ratings`)

解決した依頼にお客様が付ける評価。依頼ごとに 1 件。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| 評価 | `rating` | 1 から 5 |
| コメント | `comment` | |
| 評価日時 | `rated_at` | |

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

## 営業時間と SLA

SLA の時間は営業時間だけを数える。営業時間はプロジェクトの営業カレンダーで決まる。SLA の目標は、プロジェクトの既定・依頼タイプごと・独自の指標の 3 つで持つ。

```mermaid
erDiagram
    project_calendars["営業カレンダー"]
    project_working_hours["営業時間"]
    project_holidays["祝日"]
    project_sla_goals["プロジェクトの SLA 目標"]
    request_type_sla_goals["依頼タイプの SLA 目標"]
    sla_metrics["SLA の指標"]
    sla_metric_goals["SLA の指標の目標"]
    service_projects["サービスプロジェクト"]
    request_types["依頼タイプ"]
    service_projects ||--o| project_calendars : "プロジェクト"
    project_calendars ||--o{ project_holidays : "プロジェクト"
    service_projects ||--o{ project_sla_goals : "プロジェクト"
    project_calendars ||--o{ project_working_hours : "プロジェクト"
    request_types ||--o{ request_type_sla_goals : "依頼タイプ"
    sla_metrics ||--o{ sla_metric_goals : "指標"
    service_projects ||--o{ sla_metrics : "プロジェクト"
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

## 受付チャネル

ポータル以外から依頼を受け付ける窓口。メールと Webhook がある。

```mermaid
erDiagram
    project_email_channels["メールの受付窓口"]
    received_mails["受信済みのメール"]
    request_webhooks["依頼の Webhook"]
    webhook_alerts["Webhook のアラート"]
    service_projects["サービスプロジェクト"]
    request_types["依頼タイプ"]
    users["利用者"]
    service_requests["依頼"]
    service_projects ||--o| project_email_channels : "プロジェクト"
    request_types ||--o| project_email_channels : "依頼タイプ"
    service_projects ||--o{ request_webhooks : "プロジェクト"
    users ||--o{ request_webhooks : "報告者"
    request_types ||--o{ request_webhooks : "依頼タイプ"
    service_requests ||--o{ webhook_alerts : "依頼"
    request_webhooks ||--o{ webhook_alerts : "Webhook"
```

### メールの受付窓口 (`project_email_channels`)

プロジェクトごとに 1 つまで。このアドレスに届いたメールから、決めた依頼タイプの依頼を作る。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プロジェクト | `project_id` | |
| アドレス | `address` | 小文字で持ち、テナントの中で一意 |
| 依頼タイプ | `request_type_id` | 同じプロジェクトの依頼タイプ |

### 受信済みのメール (`received_mails`)

同じメールから依頼を 2 度作らないために、処理したメールの Message-ID を覚える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| Message-ID | `message_id` | |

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

### Webhook のアラート (`webhook_alerts`)

Webhook が送ってきたアラートのキーと、作った依頼の組。同じキーの通知は同じ依頼にまとめる。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| Webhook | `webhook_id` | |
| アラートのキー | `alert_key` | 送り元が付けた識別子 |
| 依頼 | `request_id` | |

## お客様への連絡と定型文

```mermaid
erDiagram
    customer_notice_templates["お客様への通知のひな形"]
    reply_templates["返信の定型文"]
    service_projects["サービスプロジェクト"]
    service_projects ||--o{ customer_notice_templates : "プロジェクト"
    service_projects ||--o{ reply_templates : "プロジェクト"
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

### 返信の定型文 (`reply_templates`)

エージェントがコメントに差し込む定型文。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 定型文 ID | `id` | |
| プロジェクト | `project_id` | |
| 名前 | `name` | プロジェクトの中で一意 |
| 本文 | `body` | |

## 自動化

「いつ」「どんな依頼なら」「何をする」を決めたルールで、依頼の操作を自動にする。

```mermaid
erDiagram
    automation_rules["自動化のルール"]
    automation_runs["自動化の実行記録"]
    service_projects["サービスプロジェクト"]
    service_requests["依頼"]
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

## ナレッジベース

お客様が自分で解決するための記事。

```mermaid
erDiagram
    articles["記事"]
    request_articles["依頼から作った記事"]
    article_feedback["記事の評価"]
    article_thumbnails["記事のサムネイル"]
    users["利用者"]
    service_projects["サービスプロジェクト"]
    service_requests["依頼"]
    articles ||--o{ article_feedback : "記事"
    users ||--o{ article_feedback : "利用者"
    articles ||--o| article_thumbnails : "記事"
    service_projects ||--o{ articles : "プロジェクト"
    articles ||--o| request_articles : "記事"
    service_requests ||--o{ request_articles : "依頼"
```

### 記事 (`articles`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 記事 ID | `id` | |
| プロジェクト | `project_id` | |
| 題名 | `title` | |
| 本文 | `body` | |
| 公開 | `published` | 偽なら下書きで、エージェントだけが見る |
| 更新日時 | `updated_at` | |

### 依頼から作った記事 (`request_articles`)

解決した依頼から作った記事と、元の依頼の結び付き。記事ごとに 1 件。依頼のサービスアカウントで分ける。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 記事 | `article_id` | |
| 依頼 | `request_id` | 1 件の依頼から 10 件まで |

### 記事の評価 (`article_feedback`)

記事が役に立ったかどうかの、利用者ごとの評価。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 記事 | `article_id` | |
| 利用者 | `user_id` | |
| 役に立った | `helpful` | |
| 更新日時 | `updated_at` | |

### 記事のサムネイル (`article_thumbnails`)

記事の一覧に出す画像。記事ごとに 1 つまで。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 記事 | `article_id` | |
| 画像 | `image` | |
| 更新日時 | `updated_at` | |

## 資産とサービス

依頼に結び付ける、組織の資産 (PC やライセンスなど) と、提供しているサービス。

```mermaid
erDiagram
    asset_types["資産の種類"]
    assets["資産"]
    asset_relations["資産の関係"]
    request_assets["依頼の資産"]
    services["サービス"]
    service_assets["サービスを支える資産"]
    request_services["依頼の影響するサービス"]
    users["利用者"]
    service_accounts["サービスアカウント"]
    service_requests["依頼"]
    assets ||--o{ asset_relations : "依存元の資産"
    assets ||--o{ asset_relations : "依存先の資産"
    users |o--o{ assets : "持ち主"
    service_accounts ||--o{ assets : "サービスアカウント"
    asset_types ||--o{ assets : "種類"
    assets ||--o{ request_assets : "資産"
    service_requests ||--o{ request_assets : "依頼"
    service_requests ||--o{ request_services : "依頼"
    services ||--o{ request_services : "サービス"
    assets ||--o{ service_assets : "資産"
    services ||--o{ service_assets : "サービス"
    users |o--o{ services : "責任者"
```

### 資産の種類 (`asset_types`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 種類 ID | `id` | |
| 名前 | `name` | 大文字と小文字を区別せずに一意 |
| 属性名 | `attributes` | この種類の資産が持つ属性の名前 (20 個まで) |
| 作成日時 | `created_at` | |

### 資産 (`assets`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 資産 ID | `id` | |
| サービスアカウント | `service_account_id` | |
| 種類 | `type_id` | 資産のある種類は消せない |
| 名前 | `name` | 種類の中で大文字と小文字を区別せずに一意 |
| 持ち主 | `owner_id` | 利用者を消すと空になる |
| 属性 | `attributes` | 種類の属性名ごとの値 (名前と値の組の配列) |
| 作成日時 | `created_at` | |
| 更新日時 | `updated_at` | |

### 資産の関係 (`asset_relations`)

資産どうしの依存。依存先が止まると依存元に影響が及ぶ。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 関係 ID | `id` | |
| 依存元の資産 | `from_id` | 資産を消すと関係も消える |
| 依存先の資産 | `to_id` | 依存元と異なる。同じ組は 1 度だけ (逆向きは別の関係)。資産を消すと関係も消える |
| 種類 | `kind` | `DEPENDS_ON` (依存する)・`RUNS_ON` (上で動く)・`PART_OF` (一部である) |
| 作成日時 | `created_at` | |

### 依頼の資産 (`request_assets`)

依頼と資産の多対多の関連。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| 資産 | `asset_id` | |

### サービス (`services`)

サービスカタログに載せる、組織が提供するサービス。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| サービス ID | `id` | |
| 名前 | `name` | 大文字と小文字を区別せずに一意 |
| 説明 | `description` | |
| 重要度 | `tier` | `TIER_1` (最も重要) から `TIER_4` |
| 責任者 | `owner_id` | 選ぶときはエージェントか管理者。後でロールが変わっても、管理者が変えるまで残る。利用者を消すと空になる。空でもよい |

### サービスを支える資産 (`service_assets`)

サービスと、そのサービスが動くのに要る資産の多対多の関連。資産が止まると、サービスに影響が及ぶ。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| サービス | `service_id` | サービスを消すと関連も消える |
| 資産 | `asset_id` | 資産を消すと関連も消える |

### 依頼の影響するサービス (`request_services`)

依頼 (主にインシデント) と、影響を受けるサービスの多対多の関連。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼 | `request_id` | |
| サービス | `service_id` | |

## アラートとオンコール

監視ツールからのアラートを受け、オンコールの当番に知らせ、応答がなければエスカレーションする。

```mermaid
erDiagram
    alert_integrations["アラートの連携"]
    alerts["アラート"]
    escalation_steps["エスカレーションの手順"]
    alert_escalations["アラートのエスカレーション"]
    on_call_rotations["オンコールのローテーション"]
    on_call_members["オンコールのメンバー"]
    on_call_overrides["オンコールの代わり"]
    service_projects["サービスプロジェクト"]
    service_accounts["サービスアカウント"]
    users["利用者"]
    service_requests["依頼"]
    alerts ||--o{ alert_escalations : "アラート"
    service_projects ||--o{ alert_integrations : "プロジェクト"
    service_accounts ||--o{ alert_integrations : "届け先のサービスアカウント"
    users |o--o{ alerts : "確認した人"
    users |o--o{ alerts : "閉じた人"
    alert_integrations |o--o{ alerts : "連携"
    service_projects ||--o{ alerts : "プロジェクト"
    service_requests |o--o{ alerts : "依頼"
    users |o--o{ alerts : "対応者"
    service_accounts ||--o{ alerts : "サービスアカウント"
    service_projects ||--o{ escalation_steps : "プロジェクト"
    users |o--o{ escalation_steps : "利用者"
    on_call_rotations ||--o{ on_call_members : "プロジェクト"
    users ||--o{ on_call_members : "メンバー"
    on_call_rotations ||--o{ on_call_overrides : "プロジェクト"
    users ||--o{ on_call_overrides : "代わりの当番"
    service_projects ||--o| on_call_rotations : "プロジェクト"
```

### アラートの連携 (`alert_integrations`)

監視ツールがアラートを送る窓口。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 連携 ID | `id` | |
| プロジェクト | `project_id` | |
| 名前 | `name` | |
| トークンのハッシュ | `token_hash` | 一意 |
| 届け先のサービスアカウント | `target_service_account_id` | 届いたアラートを入れるサービスアカウント |
| 作成日時 | `created_at` | |
| 最後に受け付けた日時 | `last_received_at` | |

### アラート (`alerts`)

監視ツールなどから届いた異常の知らせ。閉じていない同じ連携・同じ別名のアラートは 1 つにまとめ、発生回数を数える。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| アラート ID | `id` | |
| サービスアカウント | `service_account_id` | 受け付けたアラートは既定のサービスアカウントに入る |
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

## キューの保存フィルター

```mermaid
erDiagram
    saved_queue_filters["保存フィルター"]
    users["利用者"]
    users ||--o{ saved_queue_filters : "持ち主"
```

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
| 報告者の文字列 | `reporter_text` | 報告者の名前やメールアドレスに含む文字列 |
| 作成からの日数 | `created_within_days` | この日数の間に作った依頼 (1 から 365) |
| 更新のない日数 | `not_updated_for_days` | この日数より長く更新のない依頼 (1 から 365) |
| 並び順 | `queue_order` | `RECENTLY_UPDATED`・`LEAST_RECENTLY_UPDATED`・`NEWEST`・`OLDEST`・`PRIORITY` |
| チーム | `team_ids` | |

## 監査ログ

```mermaid
erDiagram
    audit_entries["監査ログ"]
    users["利用者"]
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
