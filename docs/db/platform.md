# 基盤 (`platform`)

ほかのすべてのドメインが使う、利用者、顧客企業と組織、主管部、サービス、リクエストタイプ、ワークフロー、チーム、営業時間と、サービスデスク全体の設定。バックエンドの `platform` グループの機能 (identity、organization、department、itservice、team、workflow、branding) が持つ。

前半の主題領域の節が論理設計 (実体・属性・関連) で、後半の「物理設計」の節が表・列・制約・索引。サービスデスク全体の方針とドメインの一覧は [DB の設計書](README.md) にある。

このファイルは `node scripts/check-db-docs.mjs --write` が生成する。手で編集しない。実体と属性の論理名と説明はマイグレーション `R__comments.sql` の `COMMENT ON` (`<論理名>: <説明>`)、ドメインと主題領域は `scripts/db-domains.json` に書く。

## 利用者と組織

ログインする人と、お客様の所属する顧客企業と組織を表す。利用者の役割はお客様 (`CUSTOMER`)・エージェント (`AGENT`)・管理者 (`ADMIN`) の 3 つ。サービスデスク全体の設定もここに置く。

```mermaid
erDiagram
    users["利用者"]
    password_setup_tokens["パスワード設定トークン"]
    limited_attempts["回数を制限する試行"]
    api_tokens["API トークン"]
    oauth_clients["MCP のクライアント"]
    oauth_codes["認可コード"]
    customer_companies["顧客企業"]
    organizations["組織"]
    organization_members["組織のメンバー"]
    sign_up_settings["お客様の登録の設定"]
    branding["サービスデスクの設定"]
    logos["ロゴ"]
    users ||--o{ api_tokens : "利用者"
    oauth_clients ||--o{ oauth_codes : "クライアント"
    users ||--o{ oauth_codes : "利用者"
    organizations ||--o{ organization_members : "組織"
    users ||--o{ organization_members : "利用者"
    customer_companies ||--o{ organizations : "顧客企業"
    users ||--o{ password_setup_tokens : "利用者"
```

### 利用者 (`users`)

ログインする人。お客様・エージェント・管理者のいずれか。退職などで使わなくなった利用者は削除せず無効にする。前のシステムから取り込んだ問い合わせの報告者にする移行用のアカウント「旧システムから移行」(ID が `00000000-0000-4000-8000-000000000001`) を 1 つだけ持つ。無効のお客様で、ログインできず、利用者の一覧に出さない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 利用者 ID | `id` | |
| メールアドレス | `email` | ログインに使う。小文字で持ち、一意 |
| 表示名 | `display_name` | |
| パスワードのハッシュ | `password_hash` | 招待されてまだパスワードを決めていない利用者は空 |
| 役割 | `role` | `CUSTOMER` (お客様) か `AGENT` (スタッフ)。管理者かどうかは持たず、システム管理部の責任者かどうかで決まる |
| 作成日時 | `created_at` | |
| 無効にした日時 | `deactivated_at` | 空なら有効。無効の利用者はログインできない |

### パスワード設定トークン (`password_setup_tokens`)

招待やパスワードの再設定のメールに入れる一度きりのトークン。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| トークンのハッシュ | `token_hash` | |
| 利用者 | `user_id` | パスワードを設定する利用者 |
| 有効期限 | `expires_at` | |

### 回数を制限する試行 (`limited_attempts`)

ログインの失敗、パスワードの再設定のメール、お客様の登録の記録。総当たりとメールの送りつけを防ぐため、アカウント (入力されたメールアドレス) ごとと送り元の IP アドレスごとに、決まった時間の中の数を数え、上限に達したら受け付けない。利用者の無いメールアドレスも数えるので、利用者は参照しない。いちばん長い時間 (1 時間) より古い行は、記録を足すときに消す。ログインに成功すると、そのアカウントのログインの失敗を消す。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| ID | `id` | |
| 種類 | `kind` | `SIGN_IN_FAILURE` (ログインの失敗。15 分にアカウントごと 5 回、IP アドレスごと 50 回まで)、`PASSWORD_RESET` (再設定のメール)・`SIGN_UP` (お客様の登録。どちらも 1 時間にアカウントごと 3 回、IP アドレスごと 20 回まで) |
| アカウント | `account` | 入力されたメールアドレスを小文字にしたもの |
| 送り元の IP アドレス | `client_address` | |
| 試行の日時 | `attempted_at` | |

### API トークン (`api_tokens`)

利用者が REST API を使うためのトークン。利用者が自分で発行し、取り消す。アプリの接続 (OAuth) の許可でもできる。パスワードを再設定するとすべて消す。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| API トークン ID | `id` | |
| 利用者 | `user_id` | トークンの持ち主。このトークンでの操作は持ち主の権限で行う |
| 名前 | `name` | 用途を見分けるための名前 |
| トークンのハッシュ | `token_hash` | 一意 |
| 作成日時 | `created_at` | |
| 最後に使った日時 | `last_used_at` | 一度も使っていなければ空 |
| 範囲 | `scope` | すべての API (`EVERY_API`) か、AI エージェントの接続 (`/api/mcp`) だけ (`MCP_TOOLS`)。アプリの接続で作ったものは後者 |
| 有効期限 | `expires_at` | 作成から 1〜365 日 (アプリの接続は 90 日)。過ぎたトークンは使えず、持ち主が次に作るときに消す |

### MCP のクライアント (`oauth_clients`)

利用者の権限で MCP サーバーを使うエージェント (Claude Code、Copilot Studio など)。エージェントが自分で登録する (OAuth の動的クライアント登録)。登録だけでは何の権限も持たない。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| クライアント ID | `id` | 推測できない文字列 |
| 名前 | `name` | 許可の画面と API トークンの名前に出す。登録で名前が無ければ「名前のないアプリ」 |
| 戻り先 | `redirect_uris` | 許可の結果を返してよい URI。https、手元のアドレス、アプリ固有のスキームに限る |
| クライアントの秘密のハッシュ | `secret_hash` | 登録で秘密を求めたクライアント (Copilot Studio など) だけ。コードの交換のときに秘密と突き合わせる |

### 認可コード (`oauth_codes`)

利用者がアプリの接続を許可したときに作る、1 回だけ使える 5 分のコード。エージェントがこれを API トークンと交換する。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| コードのハッシュ | `code_hash` | |
| クライアント | `client_id` | コードを渡したクライアント。ほかのクライアントは交換できない |
| 利用者 | `user_id` | 許可した利用者。交換で作る API トークンの持ち主 |
| 戻り先 | `redirect_uri` | コードを返した URI。交換のときに同じものを求める |
| PKCE のチャレンジ | `code_challenge` | 検証子の SHA-256。交換のときに検証子と突き合わせる |
| 有効期限 | `expires_at` | |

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
| 作成日時 | `created_at` | |
| 顧客企業 | `company_id` | 組織はちょうど 1 つの顧客企業に属する。組織のある顧客企業は消せない |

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
| お客様の自己登録 | `customer_sign_up` | お客様が自分でアカウントを作れるか |
| 行の印 | `id` | 常に真。1 件だけにするための主キー |

### サービスデスクの設定 (`branding`)

管理者が決めるサービスデスクの名前とブランドの色。全体でちょうど 1 件。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 行の印 | `id` | 常に真。1 件だけにするための主キー |
| 名前 | `name` | 画面の左上、ログインの画面、送信するメールの差出人に表示する。空にはできない |
| ブランドの色 | `color` | ボタン・リンク・選んだ項目、ヘルプセンターの上部、ログインの画面の色。決まった 7 色から選ぶ |

### ロゴ (`logos`)

管理者が決めるロゴの画像。全体で 0 か 1 件。画像の形式は中身から判定する。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 行の印 | `id` | 常に真。1 件だけにするための主キー |
| 画像 | `image` | PNG・JPEG・GIF・WebP |
| 更新日時 | `updated_at` | 画面が画像を読み直すために使う |

## 主管部

サービスを提供する自社の部門。サービスごとに 1 つを選び、所属するスタッフがそのサービスを扱う。1 人が複数の主管部に所属できる。

```mermaid
erDiagram
    departments["主管部"]
    department_members["主管部の所属者"]
    department_documents["主管部の資料"]
    users["利用者"]
    departments ||--o{ department_documents : "主管部"
    users |o--o{ department_documents : "置いた人"
    departments ||--o{ department_members : "主管部"
    users ||--o{ department_members : "所属者"
```

### 主管部 (`departments`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 主管部 ID | `id` | |
| 名前 | `name` | 大文字と小文字を区別せず一意 |
| システム管理部か | `administers_system` | このシステムを管理する主管部 (システム管理部) なら真。真の行は 1 つだけ。その責任者 (`LEAD`) がアプリの管理者になり、派遣・外部委託は置けない |
| ポータルの URL | `portal_url` | 主管部が独自に持つポータルの URL。主管部ごとに 1 つまで (無くてもよい)。http か https で、ホストがあり、2,000 文字まで。管理者とその主管部の責任者が決め、画面のリンクは新しいタブで開く。主管部のサービスを使えるお客様にも、サービスの画面に URL だけを見せる |

### 主管部の所属者 (`department_members`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 主管部 | `department_id` | |
| 所属者 | `user_id` | エージェントか管理者 |
| ロール | `role` | `LEAD` (責任者)、`REGULAR` (社員)、`CONTRACT` (派遣・外部委託)。責任者は自部門の所属者とロールを変えられる |

### 主管部の資料 (`department_documents`)

主管部の所属者だけが読む資料のファイル (手順書や台帳など)。所属者 (派遣・外部委託を含む) と管理者が読み、責任者・社員・管理者が置いて消す。AI アシスタントは、聞いた担当者が読める資料だけを、抜き出した文字で探す。主管部ごとに 200 件まで。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 資料 ID | `id` | |
| 主管部 | `department_id` | 主管部を消すと資料も消える |
| 題名 | `title` | 200 文字まで。省くとファイル名 |
| ファイル名 | `file_name` | |
| 形式 | `content_type` | |
| 大きさ | `size_bytes` | 1 バイトから 10 MB。中身の大きさと一致する |
| 中身 | `content` | |
| 抜き出した文字 | `text_content` | テキストと PDF から抜き出した文字 (20 万文字まで)。読めない形式では空 |
| 置いた人 | `uploader_id` | 利用者を消すと空 |
| 置いた日時 | `uploaded_at` | |

## サービス

依頼を受け付けて対応する単位。サービスごとにポータル、リクエストタイプ、ワークフロー、SLA などを持つ。

```mermaid
erDiagram
    services["サービス"]
    departments["主管部"]
    departments ||--o{ services : "主管部"
```

### サービス (`services`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| サービス ID | `id` | |
| キー | `key` | 依頼の番号の前に付ける英大文字と数字 (2-10 文字)。一意 |
| 名前 | `name` | |
| 説明 | `description` | |
| 作成日時 | `created_at` | |
| 依頼の採番カウンター | `request_counter` | 最後に採番した依頼の番号 |
| ポータルの挨拶文 | `portal_greeting` | お客様のポータルの先頭に出す文 |
| ポータルの色 | `portal_color` | ポータルのテーマ色。サービスの印として、ヘルプセンター・キュー・依頼の見出しにも出す |
| 主管部 | `department_id` | サービスを扱う自社の部門。所属者 (と管理者) だけがサービスを扱う。主管部がシステム管理部のサービス (このアプリのサービス) は、契約がなくてもすべてのお客様が使える。ほかのサービスは契約が有効なお客様だけが使える |
| 重要度 | `tier` | サービスとしての重要度。`TIER_1` (最も重要) から `TIER_4` |
| ポータルのアイコン | `portal_icon` | サービスの印として、ヘルプセンター・キュー・依頼の見出しに色と並べて出す絵 |
| 回答の承認 | `replies_need_approval` | 真なら、担当者がお客様へ送る回答は主管部の責任者か社員 (本人以外) の承認を待ってから届く |

## リクエストタイプとフィールド

お客様がポータルで選ぶ依頼の種類と、その入力項目。

```mermaid
erDiagram
    request_types["リクエストタイプ"]
    request_type_fields["リクエストタイプのフィールド"]
    services["サービス"]
    request_types ||--o{ request_type_fields : "リクエストタイプ"
    services ||--o{ request_types : "サービス"
```

### リクエストタイプ (`request_types`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| リクエストタイプ ID | `id` | |
| サービス | `service_id` | |
| 名前 | `name` | サービスの中で一意 |
| 説明 | `description` | |
| 表示順 | `position` | |
| 作業の分類 | `work_category` | `SERVICE_REQUEST`・`INCIDENT`・`PROBLEM`・`CHANGE`。このリクエストタイプで作った依頼の分類になる |
| グループ名 | `group_name` | ポータルでリクエストタイプをまとめて見せる見出し。空ならグループなし |
| 標準の変更 | `standard_change` | 事前に承認済みの変更。このリクエストタイプの依頼は、ワークフローの承認の手順で承認を待たずに進む。作業の分類が `CHANGE` のときだけ真にできる |

### リクエストタイプのフィールド (`request_type_fields`)

お客様が依頼を出すときに入力する項目。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| フィールド ID | `id` | |
| リクエストタイプ | `request_type_id` | |
| ラベル | `label` | |
| 種類 | `kind` | 短いテキスト・長いテキスト・単一選択・複数選択・日付・数値・チェックボックス・利用者 |
| 必須 | `required` | |
| 選択肢 | `options` | 単一選択と複数選択だけが持つ |
| 表示順 | `position` | |
| 表示条件のフィールド | `shown_when_position` | このフィールドを出す条件にする、前にあるフィールドの表示順。空なら常に出す |
| 表示条件の選択肢 | `shown_when_option` | 条件のフィールドでこの選択肢が選ばれたときだけ出す |

## ワークフロー

サービスごとの依頼のステータスと、ステータス間の遷移。承認が必要なステータスには承認者を決める。依頼ごとの承認の進み具合は [サービスデスク](servicedesk.md) にある。

```mermaid
erDiagram
    workflow_statuses["ステータス"]
    workflow_transitions["ステータスの遷移"]
    workflow_status_approvers["ステータスの承認者"]
    users["利用者"]
    services["サービス"]
    workflow_statuses ||--o{ workflow_status_approvers : "ステータス"
    users ||--o{ workflow_status_approvers : "承認者"
    workflow_statuses |o--o{ workflow_statuses : "承認したときのステータス"
    workflow_statuses |o--o{ workflow_statuses : "却下したときのステータス"
    services ||--o{ workflow_statuses : "サービス"
    workflow_statuses ||--o{ workflow_transitions : "遷移元"
    workflow_statuses ||--o{ workflow_transitions : "遷移先"
```

### ステータス (`workflow_statuses`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| ステータス ID | `id` | |
| サービス | `service_id` | |
| 名前 | `name` | サービスの中で大文字と小文字を区別せずに一意 |
| 分類 | `category` | `WAITING_FOR_SUPPORT`・`IN_PROGRESS`・`WAITING_FOR_CUSTOMER`・`WAITING_FOR_VENDOR` (委託先の対応待ち)・`RESOLVED`・`CLOSED`。SLA やキューの絞り込みはこの分類で判断する |
| 表示順 | `position` | |
| 初期ステータス | `initial` | 依頼を作ったときのステータス。サービスに 1 つだけで、分類は `WAITING_FOR_SUPPORT` |
| 承認したときのステータス | `approved_status_id` | 承認が必要なステータスだけが持つ。同じサービスの別のステータス |
| 却下したときのステータス | `declined_status_id` | 承認したときのステータスと必ず組で持つ |
| 承認の対象 | `approval_scope` | `EVERY_REQUEST` (すべての依頼) か `HIGH_RISK_CHANGES` (リスクが高い変更だけ) |
| 必要な承認の数 | `approvals_needed` | 1 から承認者の人数まで。承認を求めないステータスは 1 |

### ステータスの遷移 (`workflow_transitions`)

あるステータスから移ってよいステータス。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| サービス | `service_id` | 遷移元と遷移先が同じサービスであることを保証する |
| 遷移元 | `from_status_id` | |
| 遷移先 | `to_status_id` | 遷移元と異なる |

### ステータスの承認者 (`workflow_status_approvers`)

承認が必要なステータスで、承認を求める利用者。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| ステータス | `status_id` | |
| 承認者 | `user_id` | |

## チーム

主管部の中でエージェントをまとめ、依頼を割り当てる単位。主管部のすべてのサービスで使う。

```mermaid
erDiagram
    teams["チーム"]
    team_members["チームのメンバー"]
    request_type_teams["リクエストタイプの担当チーム"]
    request_types["リクエストタイプ"]
    users["利用者"]
    departments["主管部"]
    request_types ||--o| request_type_teams : "リクエストタイプ"
    teams ||--o{ request_type_teams : "チーム"
    teams ||--o{ team_members : "チーム"
    users ||--o{ team_members : "メンバー"
    departments ||--o{ teams : "主管部"
    users |o--o{ teams : "最後に割り当てた人"
```

### チーム (`teams`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| チーム ID | `id` | |
| 名前 | `name` | 主管部の中で一意 |
| 割り当て方 | `assignment` | `MANUAL` (手動)・`ROUND_ROBIN` (順番)・`FEWEST_OPEN` (未解決が最も少ない人) |
| 最後に割り当てた人 | `last_assigned_id` | 順番の割り当てで次の人を決めるのに使う |
| 主管部 | `department_id` | チームを持つ主管部。主管部のすべてのサービスの依頼に付けられる |

### チームのメンバー (`team_members`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| チーム | `team_id` | |
| メンバー | `user_id` | |

### リクエストタイプの担当チーム (`request_type_teams`)

そのリクエストタイプで作った依頼を自動で割り当てるチーム。リクエストタイプごとに 1 つまで。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| リクエストタイプ | `request_type_id` | チームの主管部のサービスのリクエストタイプだけ。サービスを別の主管部に移すと外れる |
| チーム | `team_id` | |

## 営業時間

SLA の時間は営業時間だけを数える。営業時間は主管部の営業カレンダーで決まり、主管部のすべてのサービスで共通。SLA の目標は [サービスデスク](servicedesk.md) にある。

```mermaid
erDiagram
    department_calendars["営業カレンダー"]
    department_working_hours["営業時間"]
    department_holidays["休日"]
    departments["主管部"]
    departments ||--o| department_calendars : "主管部"
    department_calendars ||--o{ department_holidays : "主管部"
    department_calendars ||--o{ department_working_hours : "主管部"
```

### 営業カレンダー (`department_calendars`)

主管部ごとに 1 つ。主管部を作ると、平日 9 時から 18 時 (日本時間) で作られる。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 主管部 | `department_id` | |
| タイムゾーン | `time_zone` | 営業時間と休日を解釈するタイムゾーン (`Asia/Tokyo` など)。契約の有効期間の今日もこのタイムゾーンで決める |

### 営業時間 (`department_working_hours`)

曜日ごとの営業時間。行のない曜日は休み。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 主管部 | `department_id` | |
| 曜日 | `day_of_week` | `MONDAY` から `SUNDAY` |
| 開始時刻 | `start_time` | |
| 終了時刻 | `end_time` | 開始時刻より後 |

### 休日 (`department_holidays`)

営業時間に数えない日。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 主管部 | `department_id` | |
| 日付 | `date` | |
| 名前 | `name` | |

## 受付チャネルの設定

ポータル以外から依頼を受け付ける受け口の、サービスごとの設定。メールと Webhook がある。受け付けた記録は [自動化と連携](integration.md) にある。

```mermaid
erDiagram
    service_email_channels["メールの受け口"]
    request_webhooks["依頼の Webhook"]
    users["利用者"]
    request_types["リクエストタイプ"]
    services["サービス"]
    users ||--o{ request_webhooks : "報告者"
    request_types ||--o{ request_webhooks : "リクエストタイプ"
    services ||--o{ request_webhooks : "サービス"
    request_types ||--o| service_email_channels : "リクエストタイプ"
    services ||--o| service_email_channels : "サービス"
```

### メールの受け口 (`service_email_channels`)

サービスごとに 1 つまで。このアドレスに届いたメールから、決めたリクエストタイプの依頼を作る。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| サービス | `service_id` | |
| アドレス | `address` | 小文字で持ち、一意 |
| リクエストタイプ | `request_type_id` | 同じサービスのリクエストタイプ |

### 依頼の Webhook (`request_webhooks`)

外部のシステムから HTTP で依頼を作る受け口。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| Webhook ID | `id` | |
| サービス | `service_id` | |
| リクエストタイプ | `request_type_id` | 同じサービスのリクエストタイプ |
| 名前 | `name` | |
| トークンのハッシュ | `token_hash` | 一意 |
| 報告者 | `reporter_id` | 作った依頼の報告者にする利用者 |
| 作成日時 | `created_at` | |
| 最後に受け付けた日時 | `last_received_at` | |

## 物理設計

この節は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は前半の論理設計から取る。CI はマイグレーションとこの節が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](README.md) にある。

### 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`users`](#users) | 利用者 | 利用者と組織 | `V2__create_users.sql` |
| [`password_setup_tokens`](#password_setup_tokens) | パスワード設定トークン | 利用者と組織 | `V29__add_account_management.sql` |
| [`limited_attempts`](#limited_attempts) | 回数を制限する試行 | 利用者と組織 | `V126__create_limited_attempts.sql` |
| [`api_tokens`](#api_tokens) | API トークン | 利用者と組織 | `V33__create_api_tokens.sql` |
| [`oauth_clients`](#oauth_clients) | MCP のクライアント | 利用者と組織 | `V122__create_oauth_clients.sql` |
| [`oauth_codes`](#oauth_codes) | 認可コード | 利用者と組織 | `V122__create_oauth_clients.sql` |
| [`customer_companies`](#customer_companies) | 顧客企業 | 利用者と組織 | `V88__add_customer_companies.sql` |
| [`organizations`](#organizations) | 組織 | 利用者と組織 | `V11__create_organizations.sql` |
| [`organization_members`](#organization_members) | 組織のメンバー | 利用者と組織 | `V11__create_organizations.sql` |
| [`sign_up_settings`](#sign_up_settings) | お客様の登録の設定 | 利用者と組織 | `V76__add_tenant_name_and_logo.sql` |
| [`branding`](#branding) | サービスデスクの設定 | 利用者と組織 | `V86__serve_every_customer_from_one_service_desk.sql` |
| [`logos`](#logos) | ロゴ | 利用者と組織 | `V86__serve_every_customer_from_one_service_desk.sql` |
| [`departments`](#departments) | 主管部 | 主管部 | `V99__add_departments.sql` |
| [`department_members`](#department_members) | 主管部の所属者 | 主管部 | `V99__add_departments.sql` |
| [`department_documents`](#department_documents) | 主管部の資料 | 主管部 | `V127__add_department_documents.sql` |
| [`services`](#services) | サービス | サービス | `V105__rename_support_desks_to_services.sql` |
| [`request_types`](#request_types) | リクエストタイプ | リクエストタイプとフィールド | `V3__create_service_projects.sql` |
| [`request_type_fields`](#request_type_fields) | リクエストタイプのフィールド | リクエストタイプとフィールド | `V3__create_service_projects.sql` |
| [`workflow_statuses`](#workflow_statuses) | ステータス | ワークフロー | `V12__create_workflows.sql` |
| [`workflow_transitions`](#workflow_transitions) | ステータスの遷移 | ワークフロー | `V12__create_workflows.sql` |
| [`workflow_status_approvers`](#workflow_status_approvers) | ステータスの承認者 | ワークフロー | `V13__create_approvals.sql` |
| [`teams`](#teams) | チーム | チーム | `V47__create_teams.sql` |
| [`team_members`](#team_members) | チームのメンバー | チーム | `V47__create_teams.sql` |
| [`request_type_teams`](#request_type_teams) | リクエストタイプの担当チーム | チーム | `V49__create_request_type_teams.sql` |
| [`department_calendars`](#department_calendars) | 営業カレンダー | 営業時間 | `V106__move_business_calendars_to_departments.sql` |
| [`department_working_hours`](#department_working_hours) | 営業時間 | 営業時間 | `V106__move_business_calendars_to_departments.sql` |
| [`department_holidays`](#department_holidays) | 休日 | 営業時間 | `V106__move_business_calendars_to_departments.sql` |
| [`service_email_channels`](#service_email_channels) | メールの受け口 | 受付チャネルの設定 | `V105__rename_support_desks_to_services.sql` |
| [`request_webhooks`](#request_webhooks) | 依頼の Webhook | 受付チャネルの設定 | `V34__create_request_webhooks.sql` |

### 利用者と組織 の表

#### users

論理名: 利用者 / 主題領域: 利用者と組織 / 作成したマイグレーション: `V2__create_users.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 利用者 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `email` | メールアドレス | `text` | NOT NULL |  |  |
| 3 | `display_name` | 表示名 | `text` | NOT NULL |  |  |
| 4 | `password_hash` | パスワードのハッシュ | `text` | NULL |  |  |
| 5 | `role` | 役割 | `text` | NOT NULL |  |  |
| 6 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 7 | `deactivated_at` | 無効にした日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `users_email_is_lowercase` | 検査 |  | `CHECK ((email = lower(email)))` |
| `users_role_is_known` | 検査 |  | `CHECK ((role = ANY (ARRAY['CUSTOMER'::text, 'AGENT'::text])))` |
| `users_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `users_email_key` | 一意 |  | `btree (email)` |
| `users_pkey` | 一意 | 制約 | `btree (id)` |

#### password_setup_tokens

論理名: パスワード設定トークン / 主題領域: 利用者と組織 / 作成したマイグレーション: `V29__add_account_management.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `token_hash` | トークンのハッシュ | `text` | NOT NULL |  | PK |
| 2 | `user_id` | 利用者 | `uuid` | NOT NULL |  | FK |
| 3 | `expires_at` | 有効期限 | `timestamp with time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `password_setup_tokens_user_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `password_setup_tokens_pkey` | 主キー |  | `PRIMARY KEY (token_hash)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `password_setup_tokens_pkey` | 一意 | 制約 | `btree (token_hash)` |
| `password_setup_tokens_user_id_idx` |  |  | `btree (user_id)` |

#### limited_attempts

論理名: 回数を制限する試行 / 主題領域: 利用者と組織 / 作成したマイグレーション: `V126__create_limited_attempts.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `kind` | 種類 | `text` | NOT NULL |  |  |
| 3 | `account` | アカウント | `text` | NOT NULL |  |  |
| 4 | `client_address` | 送り元の IP アドレス | `text` | NOT NULL |  |  |
| 5 | `attempted_at` | 試行の日時 | `timestamp with time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `limited_attempts_kind_is_known` | 検査 |  | `CHECK ((kind = ANY (ARRAY['SIGN_IN_FAILURE'::text, 'PASSWORD_RESET'::text, 'SIGN_UP'::text])))` |
| `limited_attempts_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `limited_attempts_account` |  |  | `btree (kind, account, attempted_at)` |
| `limited_attempts_attempted_at` |  |  | `btree (attempted_at)` |
| `limited_attempts_client_address` |  |  | `btree (kind, client_address, attempted_at)` |
| `limited_attempts_pkey` | 一意 | 制約 | `btree (id)` |

#### api_tokens

論理名: API トークン / 主題領域: 利用者と組織 / 作成したマイグレーション: `V33__create_api_tokens.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | API トークン ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `user_id` | 利用者 | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `token_hash` | トークンのハッシュ | `text` | NOT NULL |  | UQ |
| 5 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 6 | `last_used_at` | 最後に使った日時 | `timestamp with time zone` | NULL |  |  |
| 7 | `scope` | 範囲 | `text` | NOT NULL |  |  |
| 8 | `expires_at` | 有効期限 | `timestamp with time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `api_tokens_scope_is_known` | 検査 |  | `CHECK ((scope = ANY (ARRAY['EVERY_API'::text, 'MCP_TOOLS'::text])))` |
| `api_tokens_user_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `api_tokens_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `api_tokens_token_hash_key` | 一意 |  | `UNIQUE (token_hash)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `api_tokens_pkey` | 一意 | 制約 | `btree (id)` |
| `api_tokens_token_hash_key` | 一意 | 制約 | `btree (token_hash)` |
| `api_tokens_user_id_idx` |  |  | `btree (user_id)` |

#### oauth_clients

論理名: MCP のクライアント / 主題領域: 利用者と組織 / 作成したマイグレーション: `V122__create_oauth_clients.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | クライアント ID | `text` | NOT NULL |  | PK |
| 2 | `name` | 名前 | `text` | NOT NULL |  |  |
| 3 | `redirect_uris` | 戻り先 | `text[]` | NOT NULL |  |  |
| 4 | `secret_hash` | クライアントの秘密のハッシュ | `text` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `oauth_clients_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `oauth_clients_pkey` | 一意 | 制約 | `btree (id)` |

#### oauth_codes

論理名: 認可コード / 主題領域: 利用者と組織 / 作成したマイグレーション: `V122__create_oauth_clients.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `code_hash` | コードのハッシュ | `text` | NOT NULL |  | PK |
| 2 | `client_id` | クライアント | `text` | NOT NULL |  | FK |
| 3 | `user_id` | 利用者 | `uuid` | NOT NULL |  | FK |
| 4 | `redirect_uri` | 戻り先 | `text` | NOT NULL |  |  |
| 5 | `code_challenge` | PKCE のチャレンジ | `text` | NOT NULL |  |  |
| 6 | `expires_at` | 有効期限 | `timestamp with time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `oauth_codes_client_id_fkey` | 外部キー | [`oauth_clients`](#oauth_clients) | `FOREIGN KEY (client_id) REFERENCES oauth_clients(id) ON DELETE CASCADE` |
| `oauth_codes_user_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `oauth_codes_pkey` | 主キー |  | `PRIMARY KEY (code_hash)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `oauth_codes_client_id_idx` |  |  | `btree (client_id)` |
| `oauth_codes_pkey` | 一意 | 制約 | `btree (code_hash)` |
| `oauth_codes_user_id_idx` |  |  | `btree (user_id)` |

#### customer_companies

論理名: 顧客企業 / 主題領域: 利用者と組織 / 作成したマイグレーション: `V88__add_customer_companies.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 顧客企業 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `name` | 企業名 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `customer_companies_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `customer_companies_name_key` | 一意 |  | `btree (lower(name))` |
| `customer_companies_pkey` | 一意 | 制約 | `btree (id)` |

#### organizations

論理名: 組織 / 主題領域: 利用者と組織 / 作成したマイグレーション: `V11__create_organizations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 組織 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `name` | 組織名 | `text` | NOT NULL |  |  |
| 3 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 4 | `company_id` | 顧客企業 | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `organizations_company_id_fkey` | 外部キー | [`customer_companies`](#customer_companies) | `FOREIGN KEY (company_id) REFERENCES customer_companies(id)` |
| `organizations_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `organizations_company` |  |  | `btree (company_id)` |
| `organizations_name_key` | 一意 |  | `btree (lower(name))` |
| `organizations_pkey` | 一意 | 制約 | `btree (id)` |

#### organization_members

論理名: 組織のメンバー / 主題領域: 利用者と組織 / 作成したマイグレーション: `V11__create_organizations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `organization_id` | 組織 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 利用者 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `organization_members_organization_id_fkey` | 外部キー | [`organizations`](#organizations) | `FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE` |
| `organization_members_user_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `organization_members_pkey` | 主キー |  | `PRIMARY KEY (organization_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `organization_members_pkey` | 一意 | 制約 | `btree (organization_id, user_id)` |
| `organization_members_user_id_idx` |  |  | `btree (user_id)` |

#### sign_up_settings

論理名: お客様の登録の設定 / 主題領域: 利用者と組織 / 作成したマイグレーション: `V76__add_tenant_name_and_logo.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `customer_sign_up` | お客様の自己登録 | `boolean` | NOT NULL | `false` |  |
| 2 | `id` | 行の印 | `boolean` | NOT NULL | `true` | PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `sign_up_settings_has_one_row` | 検査 |  | `CHECK (id)` |
| `sign_up_settings_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `sign_up_settings_pkey` | 一意 | 制約 | `btree (id)` |

#### branding

論理名: サービスデスクの設定 / 主題領域: 利用者と組織 / 作成したマイグレーション: `V86__serve_every_customer_from_one_service_desk.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 行の印 | `boolean` | NOT NULL | `true` | PK |
| 2 | `name` | 名前 | `text` | NOT NULL |  |  |
| 3 | `color` | ブランドの色 | `text` | NOT NULL | `'INDIGO'::text` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `branding_color_is_known` | 検査 |  | `CHECK ((color = ANY (ARRAY['INDIGO'::text, 'BLUE'::text, 'TEAL'::text, 'GREEN'::text, 'VIOLET'::text, 'ROSE'::text, 'SLATE'::text])))` |
| `branding_has_one_row` | 検査 |  | `CHECK (id)` |
| `branding_name_is_not_blank` | 検査 |  | `CHECK ((btrim(name) <> ''::text))` |
| `branding_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `branding_pkey` | 一意 | 制約 | `btree (id)` |

#### logos

論理名: ロゴ / 主題領域: 利用者と組織 / 作成したマイグレーション: `V86__serve_every_customer_from_one_service_desk.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 行の印 | `boolean` | NOT NULL | `true` | PK |
| 2 | `image` | 画像 | `bytea` | NOT NULL |  |  |
| 3 | `updated_at` | 更新日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `logos_has_one_row` | 検査 |  | `CHECK (id)` |
| `logos_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `logos_pkey` | 一意 | 制約 | `btree (id)` |

### 主管部 の表

#### departments

論理名: 主管部 / 主題領域: 主管部 / 作成したマイグレーション: `V99__add_departments.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 主管部 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `name` | 名前 | `text` | NOT NULL |  |  |
| 3 | `administers_system` | システム管理部か | `boolean` | NOT NULL | `false` |  |
| 4 | `portal_url` | ポータルの URL | `text` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `departments_portal_url_is_web` | 検査 |  | `CHECK (((portal_url IS NULL) OR ((portal_url ~ '^https?://'::text) AND (length(portal_url) <= 2000))))` |
| `departments_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `departments_administers_system_key` | 一意 |  | `btree (administers_system) WHERE administers_system` |
| `departments_name_key` | 一意 |  | `btree (lower(name))` |
| `departments_pkey` | 一意 | 制約 | `btree (id)` |

#### department_members

論理名: 主管部の所属者 / 主題領域: 主管部 / 作成したマイグレーション: `V99__add_departments.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `department_id` | 主管部 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 所属者 | `uuid` | NOT NULL |  | FK, PK |
| 3 | `role` | ロール | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `department_members_role_is_known` | 検査 |  | `CHECK ((role = ANY (ARRAY['LEAD'::text, 'REGULAR'::text, 'CONTRACT'::text])))` |
| `department_members_department_id_fkey` | 外部キー | [`departments`](#departments) | `FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE` |
| `department_members_user_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `department_members_pkey` | 主キー |  | `PRIMARY KEY (department_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `department_members_pkey` | 一意 | 制約 | `btree (department_id, user_id)` |
| `department_members_user` |  |  | `btree (user_id)` |

#### department_documents

論理名: 主管部の資料 / 主題領域: 主管部 / 作成したマイグレーション: `V127__add_department_documents.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 資料 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `department_id` | 主管部 | `uuid` | NOT NULL |  | FK |
| 3 | `title` | 題名 | `text` | NOT NULL |  |  |
| 4 | `file_name` | ファイル名 | `text` | NOT NULL |  |  |
| 5 | `content_type` | 形式 | `text` | NOT NULL |  |  |
| 6 | `size_bytes` | 大きさ | `integer` | NOT NULL |  |  |
| 7 | `content` | 中身 | `bytea` | NOT NULL |  |  |
| 8 | `text_content` | 抜き出した文字 | `text` | NOT NULL |  |  |
| 9 | `uploader_id` | 置いた人 | `uuid` | NULL |  | FK |
| 10 | `uploaded_at` | 置いた日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `department_documents_size_matches_content` | 検査 |  | `CHECK (((size_bytes > 0) AND (size_bytes = octet_length(content))))` |
| `department_documents_department_id_fkey` | 外部キー | [`departments`](#departments) | `FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE` |
| `department_documents_uploader_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (uploader_id) REFERENCES users(id) ON DELETE SET NULL` |
| `department_documents_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `department_documents_department_id_idx` |  |  | `btree (department_id)` |
| `department_documents_pkey` | 一意 | 制約 | `btree (id)` |
| `department_documents_uploader_id_idx` |  |  | `btree (uploader_id)` |

### サービス の表

#### services

論理名: サービス / 主題領域: サービス / 作成したマイグレーション: `V105__rename_support_desks_to_services.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | サービス ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `key` | キー | `text` | NOT NULL |  |  |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `description` | 説明 | `text` | NOT NULL | `''::text` |  |
| 5 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 6 | `request_counter` | 依頼の採番カウンター | `integer` | NOT NULL | `0` |  |
| 7 | `portal_greeting` | ポータルの挨拶文 | `text` | NOT NULL | `''::text` |  |
| 8 | `portal_color` | ポータルの色 | `text` | NOT NULL | `'BLUE'::text` |  |
| 9 | `department_id` | 主管部 | `uuid` | NOT NULL |  | FK |
| 10 | `tier` | 重要度 | `text` | NOT NULL | `'TIER_3'::text` |  |
| 11 | `portal_icon` | ポータルのアイコン | `text` | NOT NULL | `'HEADSET'::text` |  |
| 12 | `replies_need_approval` | 回答の承認 | `boolean` | NOT NULL | `false` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `services_key_shape` | 検査 |  | `CHECK ((key ~ '^[A-Z][A-Z0-9]{1,9}$'::text))` |
| `services_portal_color_is_known` | 検査 |  | `CHECK ((portal_color = ANY (ARRAY['BLUE'::text, 'TEAL'::text, 'GREEN'::text, 'VIOLET'::text, 'ROSE'::text, 'AMBER'::text])))` |
| `services_portal_icon_is_known` | 検査 |  | `CHECK ((portal_icon = ANY (ARRAY['HEADSET'::text, 'NETWORK'::text, 'CLOUD'::text, 'SHIELD'::text, 'SERVER'::text, 'MONITOR'::text, 'KEY'::text, 'MAIL'::text, 'DATABASE'::text, 'PHONE'::text])))` |
| `services_tier_is_known` | 検査 |  | `CHECK ((tier = ANY (ARRAY['TIER_1'::text, 'TIER_2'::text, 'TIER_3'::text, 'TIER_4'::text])))` |
| `services_department_id_fkey` | 外部キー | [`departments`](#departments) | `FOREIGN KEY (department_id) REFERENCES departments(id)` |
| `services_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `services_department` |  |  | `btree (department_id)` |
| `services_key_key` | 一意 |  | `btree (key)` |
| `services_pkey` | 一意 | 制約 | `btree (id)` |

### リクエストタイプとフィールド の表

#### request_types

論理名: リクエストタイプ / 主題領域: リクエストタイプとフィールド / 作成したマイグレーション: `V3__create_service_projects.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | リクエストタイプ ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `description` | 説明 | `text` | NOT NULL | `''::text` |  |
| 5 | `position` | 表示順 | `integer` | NOT NULL |  |  |
| 6 | `work_category` | 作業の分類 | `text` | NOT NULL | `'SERVICE_REQUEST'::text` |  |
| 7 | `group_name` | グループ名 | `text` | NOT NULL | `''::text` |  |
| 8 | `standard_change` | 標準の変更 | `boolean` | NOT NULL | `false` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_types_standard_change_is_a_change` | 検査 |  | `CHECK (((NOT standard_change) OR (work_category = 'CHANGE'::text)))` |
| `request_types_work_category_is_known` | 検査 |  | `CHECK ((work_category = ANY (ARRAY['SERVICE_REQUEST'::text, 'INCIDENT'::text, 'PROBLEM'::text, 'CHANGE'::text])))` |
| `request_types_service_id_fkey` | 外部キー | [`services`](#services) | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `request_types_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_types_id_service_key` | 一意 |  | `btree (id, service_id)` |
| `request_types_pkey` | 一意 | 制約 | `btree (id)` |
| `request_types_service_name_key` | 一意 |  | `btree (service_id, name)` |

#### request_type_fields

論理名: リクエストタイプのフィールド / 主題領域: リクエストタイプとフィールド / 作成したマイグレーション: `V3__create_service_projects.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | フィールド ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `request_type_id` | リクエストタイプ | `uuid` | NOT NULL |  | FK |
| 3 | `label` | ラベル | `text` | NOT NULL |  |  |
| 4 | `kind` | 種類 | `text` | NOT NULL |  |  |
| 5 | `required` | 必須 | `boolean` | NOT NULL |  |  |
| 6 | `options` | 選択肢 | `text[]` | NOT NULL | `'{}'::text[]` |  |
| 7 | `position` | 表示順 | `integer` | NOT NULL |  |  |
| 8 | `shown_when_position` | 表示条件のフィールド | `integer` | NULL |  |  |
| 9 | `shown_when_option` | 表示条件の選択肢 | `text` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_type_fields_condition_is_whole` | 検査 |  | `CHECK (((shown_when_position IS NULL) = (shown_when_option IS NULL)))` |
| `request_type_fields_condition_looks_back` | 検査 |  | `CHECK (((shown_when_position IS NULL) OR ((shown_when_position >= 0) AND (shown_when_position < "position"))))` |
| `request_type_fields_kind_is_known` | 検査 |  | `CHECK ((kind = ANY (ARRAY['SHORT_TEXT'::text, 'LONG_TEXT'::text, 'SELECT'::text, 'MULTI_SELECT'::text, 'DATE'::text, 'NUMBER'::text, 'CHECKBOX'::text, 'USER'::text])))` |
| `request_type_fields_options_only_for_select` | 検査 |  | `CHECK (((kind = ANY (ARRAY['SELECT'::text, 'MULTI_SELECT'::text])) = (cardinality(options) > 0)))` |
| `request_type_fields_request_type_id_fkey` | 外部キー | [`request_types`](#request_types) | `FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE` |
| `request_type_fields_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_type_fields_pkey` | 一意 | 制約 | `btree (id)` |
| `request_type_fields_request_type_id` |  |  | `btree (request_type_id, "position")` |

### ワークフロー の表

#### workflow_statuses

論理名: ステータス / 主題領域: ワークフロー / 作成したマイグレーション: `V12__create_workflows.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | ステータス ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `category` | 分類 | `text` | NOT NULL |  |  |
| 5 | `position` | 表示順 | `integer` | NOT NULL |  |  |
| 6 | `initial` | 初期ステータス | `boolean` | NOT NULL | `false` |  |
| 7 | `approved_status_id` | 承認したときのステータス | `uuid` | NULL |  | FK |
| 8 | `declined_status_id` | 却下したときのステータス | `uuid` | NULL |  | FK |
| 9 | `approval_scope` | 承認の対象 | `text` | NOT NULL | `'EVERY_REQUEST'::text` |  |
| 10 | `approvals_needed` | 必要な承認の数 | `integer` | NOT NULL | `1` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `workflow_statuses_approval_has_both_outcomes` | 検査 |  | `CHECK (((approved_status_id IS NULL) = (declined_status_id IS NULL)))` |
| `workflow_statuses_approval_moves_on` | 検査 |  | `CHECK (((approved_status_id <> id) AND (declined_status_id <> id)))` |
| `workflow_statuses_approval_scope_is_known` | 検査 |  | `CHECK ((approval_scope = ANY (ARRAY['EVERY_REQUEST'::text, 'HIGH_RISK_CHANGES'::text])))` |
| `workflow_statuses_approvals_needed_in_range` | 検査 |  | `CHECK (((approvals_needed >= 1) AND (approvals_needed <= 10)))` |
| `workflow_statuses_category_is_known` | 検査 |  | `CHECK ((category = ANY (ARRAY['WAITING_FOR_SUPPORT'::text, 'IN_PROGRESS'::text, 'WAITING_FOR_CUSTOMER'::text, 'WAITING_FOR_VENDOR'::text, 'RESOLVED'::text, 'CLOSED'::text])))` |
| `workflow_statuses_initial_waits_for_support` | 検査 |  | `CHECK (((NOT initial) OR (category = 'WAITING_FOR_SUPPORT'::text)))` |
| `workflow_statuses_approved_in_same_service` | 外部キー | [`workflow_statuses`](#workflow_statuses) | `FOREIGN KEY (approved_status_id, service_id) REFERENCES workflow_statuses(id, service_id)` |
| `workflow_statuses_declined_in_same_service` | 外部キー | [`workflow_statuses`](#workflow_statuses) | `FOREIGN KEY (declined_status_id, service_id) REFERENCES workflow_statuses(id, service_id)` |
| `workflow_statuses_service_id_fkey` | 外部キー | [`services`](#services) | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `workflow_statuses_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `workflow_statuses_approved_in_same_service_idx` |  |  | `btree (approved_status_id, service_id)` |
| `workflow_statuses_declined_in_same_service_idx` |  |  | `btree (declined_status_id, service_id)` |
| `workflow_statuses_id_service_key` | 一意 | 制約 | `btree (id, service_id)` |
| `workflow_statuses_initial_key` | 一意 |  | `btree (service_id) WHERE initial` |
| `workflow_statuses_name_key` | 一意 |  | `btree (service_id, lower(name))` |
| `workflow_statuses_pkey` | 一意 | 制約 | `btree (id)` |

#### workflow_transitions

論理名: ステータスの遷移 / 主題領域: ワークフロー / 作成したマイグレーション: `V12__create_workflows.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
| 2 | `from_status_id` | 遷移元 | `uuid` | NOT NULL |  | FK, PK |
| 3 | `to_status_id` | 遷移先 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `workflow_transitions_move_somewhere` | 検査 |  | `CHECK ((from_status_id <> to_status_id))` |
| `workflow_transitions_from_status_id_service_id_fkey` | 外部キー | [`workflow_statuses`](#workflow_statuses) | `FOREIGN KEY (from_status_id, service_id) REFERENCES workflow_statuses(id, service_id) ON DELETE CASCADE` |
| `workflow_transitions_to_status_id_service_id_fkey` | 外部キー | [`workflow_statuses`](#workflow_statuses) | `FOREIGN KEY (to_status_id, service_id) REFERENCES workflow_statuses(id, service_id) ON DELETE CASCADE` |
| `workflow_transitions_pkey` | 主キー |  | `PRIMARY KEY (from_status_id, to_status_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `workflow_transitions_from_status_id_service_id_idx` |  |  | `btree (from_status_id, service_id)` |
| `workflow_transitions_pkey` | 一意 | 制約 | `btree (from_status_id, to_status_id)` |
| `workflow_transitions_service` |  |  | `btree (service_id)` |
| `workflow_transitions_to_status_id_service_id_idx` |  |  | `btree (to_status_id, service_id)` |

#### workflow_status_approvers

論理名: ステータスの承認者 / 主題領域: ワークフロー / 作成したマイグレーション: `V13__create_approvals.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `status_id` | ステータス | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 承認者 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `workflow_status_approvers_status_id_fkey` | 外部キー | [`workflow_statuses`](#workflow_statuses) | `FOREIGN KEY (status_id) REFERENCES workflow_statuses(id) ON DELETE CASCADE` |
| `workflow_status_approvers_user_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `workflow_status_approvers_pkey` | 主キー |  | `PRIMARY KEY (status_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `workflow_status_approvers_pkey` | 一意 | 制約 | `btree (status_id, user_id)` |
| `workflow_status_approvers_user_id_idx` |  |  | `btree (user_id)` |

### チーム の表

#### teams

論理名: チーム / 主題領域: チーム / 作成したマイグレーション: `V47__create_teams.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | チーム ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `name` | 名前 | `text` | NOT NULL |  | UQ |
| 3 | `assignment` | 割り当て方 | `text` | NOT NULL | `'MANUAL'::text` |  |
| 4 | `last_assigned_id` | 最後に割り当てた人 | `uuid` | NULL |  | FK |
| 5 | `department_id` | 主管部 | `uuid` | NOT NULL |  | FK, UQ |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `teams_assignment_is_known` | 検査 |  | `CHECK ((assignment = ANY (ARRAY['MANUAL'::text, 'ROUND_ROBIN'::text, 'FEWEST_OPEN'::text])))` |
| `teams_department_id_fkey` | 外部キー | [`departments`](#departments) | `FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE` |
| `teams_last_assigned_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (last_assigned_id) REFERENCES users(id) ON DELETE SET NULL (last_assigned_id)` |
| `teams_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `teams_department_id_name_key` | 一意 |  | `UNIQUE (department_id, name)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `teams_department_id_name_key` | 一意 | 制約 | `btree (department_id, name)` |
| `teams_last_assigned_id_idx` |  |  | `btree (last_assigned_id)` |
| `teams_pkey` | 一意 | 制約 | `btree (id)` |

#### team_members

論理名: チームのメンバー / 主題領域: チーム / 作成したマイグレーション: `V47__create_teams.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `team_id` | チーム | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | メンバー | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `team_members_team_id_fkey` | 外部キー | [`teams`](#teams) | `FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE` |
| `team_members_user_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `team_members_pkey` | 主キー |  | `PRIMARY KEY (team_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `team_members_pkey` | 一意 | 制約 | `btree (team_id, user_id)` |
| `team_members_user_id_idx` |  |  | `btree (user_id)` |

#### request_type_teams

論理名: リクエストタイプの担当チーム / 主題領域: チーム / 作成したマイグレーション: `V49__create_request_type_teams.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_type_id` | リクエストタイプ | `uuid` | NOT NULL |  | FK, PK |
| 2 | `team_id` | チーム | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_type_teams_request_type_id_fkey` | 外部キー | [`request_types`](#request_types) | `FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE` |
| `request_type_teams_team_id_fkey` | 外部キー | [`teams`](#teams) | `FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE` |
| `request_type_teams_pkey` | 主キー |  | `PRIMARY KEY (request_type_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_type_teams_pkey` | 一意 | 制約 | `btree (request_type_id)` |
| `request_type_teams_team_id_idx` |  |  | `btree (team_id)` |

### 営業時間 の表

#### department_calendars

論理名: 営業カレンダー / 主題領域: 営業時間 / 作成したマイグレーション: `V106__move_business_calendars_to_departments.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `department_id` | 主管部 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `time_zone` | タイムゾーン | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `department_calendars_department_id_fkey` | 外部キー | [`departments`](#departments) | `FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE` |
| `department_calendars_pkey` | 主キー |  | `PRIMARY KEY (department_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `department_calendars_pkey` | 一意 | 制約 | `btree (department_id)` |

#### department_working_hours

論理名: 営業時間 / 主題領域: 営業時間 / 作成したマイグレーション: `V106__move_business_calendars_to_departments.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `department_id` | 主管部 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `day_of_week` | 曜日 | `text` | NOT NULL |  | PK |
| 3 | `start_time` | 開始時刻 | `time without time zone` | NOT NULL |  |  |
| 4 | `end_time` | 終了時刻 | `time without time zone` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `department_working_hours_day_of_week_is_known` | 検査 |  | `CHECK ((day_of_week = ANY (ARRAY['MONDAY'::text, 'TUESDAY'::text, 'WEDNESDAY'::text, 'THURSDAY'::text, 'FRIDAY'::text, 'SATURDAY'::text, 'SUNDAY'::text])))` |
| `department_working_hours_start_before_end` | 検査 |  | `CHECK ((start_time < end_time))` |
| `department_working_hours_department_id_fkey` | 外部キー | [`department_calendars`](#department_calendars) | `FOREIGN KEY (department_id) REFERENCES department_calendars(department_id) ON DELETE CASCADE` |
| `department_working_hours_pkey` | 主キー |  | `PRIMARY KEY (department_id, day_of_week)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `department_working_hours_pkey` | 一意 | 制約 | `btree (department_id, day_of_week)` |

#### department_holidays

論理名: 休日 / 主題領域: 営業時間 / 作成したマイグレーション: `V106__move_business_calendars_to_departments.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `department_id` | 主管部 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `date` | 日付 | `date` | NOT NULL |  | PK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `department_holidays_department_id_fkey` | 外部キー | [`department_calendars`](#department_calendars) | `FOREIGN KEY (department_id) REFERENCES department_calendars(department_id) ON DELETE CASCADE` |
| `department_holidays_pkey` | 主キー |  | `PRIMARY KEY (department_id, date)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `department_holidays_pkey` | 一意 | 制約 | `btree (department_id, date)` |

### 受付チャネルの設定 の表

#### service_email_channels

論理名: メールの受け口 / 主題領域: 受付チャネルの設定 / 作成したマイグレーション: `V105__rename_support_desks_to_services.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `service_id` | サービス | `uuid` | NOT NULL |  | FK, PK |
| 2 | `address` | アドレス | `text` | NOT NULL |  |  |
| 3 | `request_type_id` | リクエストタイプ | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `service_email_channels_address_is_lowercase` | 検査 |  | `CHECK ((address = lower(address)))` |
| `service_email_channels_request_type_in_same_service` | 外部キー | [`request_types`](#request_types) | `FOREIGN KEY (request_type_id, service_id) REFERENCES request_types(id, service_id)` |
| `service_email_channels_service_id_fkey` | 外部キー | [`services`](#services) | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `service_email_channels_pkey` | 主キー |  | `PRIMARY KEY (service_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `service_email_channels_address_key` | 一意 |  | `btree (address)` |
| `service_email_channels_pkey` | 一意 | 制約 | `btree (service_id)` |
| `service_email_channels_request_type_in_same_desk_idx` |  |  | `btree (request_type_id, service_id)` |

#### request_webhooks

論理名: 依頼の Webhook / 主題領域: 受付チャネルの設定 / 作成したマイグレーション: `V34__create_request_webhooks.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | Webhook ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
| 3 | `request_type_id` | リクエストタイプ | `uuid` | NOT NULL |  | FK |
| 4 | `name` | 名前 | `text` | NOT NULL |  |  |
| 5 | `token_hash` | トークンのハッシュ | `text` | NOT NULL |  | UQ |
| 6 | `reporter_id` | 報告者 | `uuid` | NOT NULL |  | FK |
| 7 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 8 | `last_received_at` | 最後に受け付けた日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_webhooks_reporter_id_fkey` | 外部キー | [`users`](#users) | `FOREIGN KEY (reporter_id) REFERENCES users(id)` |
| `request_webhooks_request_type_in_same_service` | 外部キー | [`request_types`](#request_types) | `FOREIGN KEY (request_type_id, service_id) REFERENCES request_types(id, service_id)` |
| `request_webhooks_service_id_fkey` | 外部キー | [`services`](#services) | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `request_webhooks_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `request_webhooks_token_hash_key` | 一意 |  | `UNIQUE (token_hash)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_webhooks_pkey` | 一意 | 制約 | `btree (id)` |
| `request_webhooks_reporter_id_idx` |  |  | `btree (reporter_id)` |
| `request_webhooks_request_type_in_same_service_idx` |  |  | `btree (request_type_id, service_id)` |
| `request_webhooks_service_id_idx` |  |  | `btree (service_id)` |
| `request_webhooks_token_hash_key` | 一意 | 制約 | `btree (token_hash)` |
