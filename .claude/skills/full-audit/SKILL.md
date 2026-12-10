---
name: full-audit
description: リポジトリ全体の総点検 (アーキテクチャ、コード、DB、セキュリティ、ユニット・結合・E2E のテスト、ドキュメント、表記の揺れ)。ユーザーが総点検や全体の見直しを頼んだときに使う。フェーズの区切りの点検は phase-review スキル。
---

# 総点検

フェーズの区切りの点検 (phase-review スキル) は、そのフェーズで変えた所を中心に見る。総点検は、フェーズに関係なくリポジトリ全体を見直し、不要なもの、非効率な処理、過度な抽象化、過不足、DB の設計の誤り、セキュリティの不備、表記の揺れ、文書とコードの乖離を探す。

見つけた問題は、直すのと同じ PR で、同じ種類の誤りを機械的に見つけるチェック (lint・ArchUnit・テスト・`scripts/check-*.mjs`) を足し、そのチェックが元の誤りで落ちることを確かめる。機械で見つけられないものだけを phase-review スキルの点検項目に足す (AGENTS.md「エラーと発見の再発防止」)。

## 1. 基準をそろえる

- AGENTS.md「コミット前に必ず通すこと」のすべてを手元で通す (バックエンドの verify、フロントエンドの check、リポジトリ全体の検査)。
- 全クラスのミューテーションテストを main で手動で起動する (`gh api -X POST repos/<owner>/<repo>/actions/workflows/ci.yml/dispatches -f ref=main`)。時間がかかるので最初に起動し、ほかの点検と並べて進める。生き残りと時間切れは直す。成功したら `node scripts/record-mutation-durations.mjs <run id>` で記録を更新する。
- main の CodeQL の開いた警告と、Security のタブで却下した警告の理由が今も成り立つか (認証の方式を変えたのに CSRF の警告を却下したまま、など)。
- main の CI と Deploy の直近の結果、開いたままの PR (Dependabot を含む)、依存の新しい版 (`npm outdated`、`./mvnw versions:display-dependency-updates`) を確かめる。外部の一時的な失敗 (Maven Central の 429 など) と、docs/roadmap.md に理由を書いた見送りは除く。

## 2. phase-review の項目を全体に当てる

phase-review スキルの項目を、直前のフェーズだけでなく全体に当てる。

## 3. 全体を見る観点

### アーキテクチャ

- docs/architecture.md のグループと機能の表、依存の向き、ArchUnit と dependency-cruiser の規則が、いまのコードの形に合っているか。規則が古いパッケージ名を指して空振りしていないか (`allowEmptyShould` は `TestRulesTest` が禁止している)。
- 画面の API を通らない入口 (メール、Webhook、スケジュール、AI アシスタント、MCP) が、画面と同じ権限の確認を通るか。AI と MCP のツールは `ArchitectureTest` の `aiToolsReadOtherFeaturesAsTheAsker` が、ほかの機能のポートや `@Component` を直接使うことを検出する。ほかの入口に同じ形の規則が要らないか。
- 機能の大きさ (1 機能 100 クラスまで) に近い機能、グループをまたぐ依存が増えている所。

### コード

- 使われていないコード: フロントエンドは knip が検出する。バックエンドは、本番のコードで宣言にしか現れない名前 (テストからしか呼ばれないメソッドやクラス) を探す。たとえば `src/main/java` の単語を数え、宣言の 1 回しか出ない名前を挙げる。
- 一覧の読み方: `LIMIT` を付けて読んだ後に Java で除いていないか、上限を付けずに全件を読んでから Java で除いて切っていないか。`git grep -n '\.limit(\|closed.contains\|hidden.contains\|findAll().stream()' -- backend/src/main` で当たりを付け、見せない範囲と上限を SQL に入れる。
- 過度な抽象化: 実装が 1 つの domain・web のインターフェース (sealed の型は除く)、1 か所からしか使わない共通の部品、使われない設定や引数。application のポート (infrastructure が実装するインターフェース) は構成の決まりなので対象外。
- コメント (`check-no-comments.mjs`)、警告 (`fail-on-warnings.sh`) は CI が検出するので、ここでは見ない。

### DB

機械で確かめていること (1. の verify と検査で落ちていなければよい。ここで読み直さない):

- `DatabaseSchemaTest`: 外部キーの索引、`_is_known` の CHECK 制約と enum の一致、書くだけで読まれない列、どの表にも主キーか一意の索引があること、ほかの索引の先頭と同じ列の索引 (重複した索引)、避ける型 (`char`・`varchar(n)`・`money`・浮動小数点・`json`・`timetz`・`serial`)、null を許す boolean、ハッシュでない秘密の列 (名前に password・secret・token を含む列)。
- `DatabaseInvariants`: 表をまたぐ整合。`StatementCountApiTest`: 主な一覧の API の N+1。`SqlClockTest`: SQL で DB の時計を読む関数。`DatabaseUserTest`: アプリが表の持ち主でない DB の利用者で接続すること。
- `scripts/check-db-docs.mjs`: 論理設計の実体・属性と、表・列の 1 対 1。物理設計の節と ER 図は生成したものと一致。`scripts/check-table-ownership.mjs`: 表の持ち主と、SQL がほかの機能の表を使う向き。`scripts/check-migrations.mjs`: 適用済みのマイグレーションの変更と番号。`scripts/check-dev-data-order.mjs`、`scripts/check-model-review.mjs`。

手で見ること。点検用の DB は、マイグレーションと開発用データを入れたもの (`cd backend && ./mvnw spring-boot:test-run` か compose) を使い、`psql` でカタログ (`pg_constraint`、`pg_index`、`information_schema.columns`) を引く。

- 論理設計 (実体・属性・関連の過不足):
  - 画面や API にある概念なのに表が無く、配列・`jsonb`・区切り文字の文字列の列に押し込んだもの。要素で検索・結合する、要素が別の実体を指す (配列の要素には外部キーを張れない) なら表にする。
  - 同じ概念の表や列が 2 つある、どの機能からも作られない・読まれない表がある (model-review スキルの観点をモデル全体に当てる)。
  - ほかの列から決まる値を重ねて持つ列、種類によって意味の変わる列、番号を付けて並べた列 (`approver1`・`approver2`)。
  - 関連の多重度と、任意か必須かが、NOT NULL・一意制約・中間の表で表せているか。多対多が中間の表になっているか。
  - 削除のときの動き (`ON DELETE CASCADE`・`SET NULL`・制限) が、`docs/db/README.md` の「関連の削除」の方針と業務の意味に合うか。`SELECT conrelid::regclass, conname, confdeltype FROM pg_constraint WHERE contype = 'f'` で一覧し、制限 (`a`) のものは、親を消す操作が先に子を片付けているか、消せないことが画面で分かるかを確かめる。
- 物理設計 (索引・列の定義・キー・制約の過不足):
  - 索引の不足: 外部キー以外で絞り込み・並べ替えに使う列。次の「性能」の手順で、件数を増やした表の実行計画を見る。使われていない索引は、E2E を流した後の `pg_stat_user_indexes` の `idx_scan = 0` で当たりを付ける (開発用データでは使われないだけのこともあるので、SQL と突き合わせる)。
  - 列の定義: null を許す列は、null の意味が設計書の属性の説明にあるか。文字列の長さ、数の範囲 (負の値、0) の上限と下限が、CHECK 制約か API の入力の検査のどちらかにあるか。既定値が業務の意味に合うか。
  - キーと制約: 業務で重複してはいけないもの (名前、キー、番号) が一意制約になっているか (大文字と小文字を区別しないものは `lower()` の一意の索引)。同じサービスの中の参照を (ID, サービス) の組で張る方針 (`docs/db/README.md`) が、新しい表にも当たっているか。列の組み合わせの規則 (片方が埋まれば他方も、など) が CHECK 制約になっているか。
  - `*_id` で終わる列で外部キーの無いもの (`information_schema.columns` と `pg_constraint` の突き合わせ) に理由があるか (`received_mails.message_id` はメールの Message-ID)。
- 性能に問題を起こしうる SQL:
  - `git grep -nE 'SELECT \*|NOT IN \(SELECT|OFFSET|LIKE :|DISTINCT|count\(\*\)' -- backend/src/main` で当たりを付ける。`NOT IN` のサブクエリ (null があると空になる。`NOT EXISTS` にする)、深いページの `OFFSET`、前方一致でない `LIKE` (`%` で始まる。件数が増えると全件を読む)、列を関数で包んだ比較 (`lower(col) =`、`col::date`) に対応する式の索引があるか、重複を消すためだけの `DISTINCT`、存在を確かめるための `count(*)`、上限の無い一覧を渡す `= ANY(:ids)`。
  - Java の側: ループの中で SQL を出す処理 (`StatementCountApiTest` が見るのは主な一覧の API だけ。スケジュールで動く処理、通知の宛先、CSV の出力、AI と MCP のツールは見ない)、`LIMIT` の無い SELECT で利用者の操作とともに増える表を読む処理、トランザクションの中で外部の HTTP やメールの送信を待つ処理 (行のロックを長く持つ)。
  - 実行計画: compose の DB で `pg_stat_statements` を有効にして (`shared_preload_libraries`) E2E を流し、合計時間と呼び出し回数の多い文を挙げる。依頼・コメント・履歴・監査ログなど件数の増える表に `generate_series` で 10 万行ほど足し、それらの文を `EXPLAIN (ANALYZE, BUFFERS)` で見て、大きな表の Seq Scan、並べ替えのためのディスクの使用、見積もりと実際の行数の大きなずれが無いか確かめる。
  - 見つけた N+1 は `StatementCountApiTest` に足す。
- マイグレーションの正常性:
  - 空の DB からすべて当たること (CI の backend と `check-db-docs.mjs`) と、適用済みのものを変えていないこと (`check-migrations.mjs`) は機械で確かめている。
  - データの入った DB に当たるか: 空の DB では通るが、行があると失敗する変更 (既定値なしの NOT NULL の列、一意制約、CHECK 制約、型の変更) がある。総点検の時点の main の 1 つ前の版を compose で開発用データ付きで起動し、そのまま main の版で起動し直して、Flyway が通るか確かめる。アプリは公開前で互換は要らない (ユーザーの指示 2026-12-04) が、デモの環境 (docs/demo.md) は前のデータのまま新しい版を当てる。
  - 開発用データ (`R__dev_*.sql`) が、何度流しても同じ結果になるか (`ON CONFLICT`)、本番のプロファイルで流れないか。
  - 1 つのマイグレーションの中で、データを移す処理が、行が 0 件・複数件のときにも意図どおりか。
- ドキュメントと実装の乖離: `check-db-docs.mjs` は実体と属性があることしか確かめない。各 `docs/db/<ドメイン>.md` の実体と属性の説明 (値の範囲、空のときの意味、削除のときの扱い) と、`docs/db/README.md` の「共通の方針」が、実際の制約・既定値・外部キーの動きと合っているか読む。
- 一般にアンチパターンとされる設計: 機械で見ていない次のものを探す。
  - 属性を「名前と値」の行で持つ表 (EAV)。項目を利用者が足せる機能 (`request_type_fields`、`staff_fields`) は意図したものなので、型と値の検査がそろっているかを見る。
  - 種類の列と ID の列で複数の表を指す関連 (外部キーを張れない)。指す先ごとに列を分けて `num_nonnulls(...) = 1` の CHECK にする (`announcement_customers` の形)。
  - 区切り文字でつないだ値、意味を持つ値を主キーにした表、論理削除の印で一意制約が壊れる表、深い木を親の ID だけで何度もたどる処理、CHECK 制約の無い状態の文字列。

### セキュリティ

機械で確かめていること (1. の verify・E2E・CodeQL で落ちていなければよい):

- 認証と認可: ArchUnit (application のユースケースの権限の注釈、`@PreAuthorize` の直書きの禁止、AI と MCP のツールの `aiToolsReadOtherFeaturesAsTheAsker`)、`CustomerReachableUseCasesTest`、`AgentScopeCoverageTest`、`StewardCoverageTest`、`CustomerLeakTest`、`AgentLeakTest`、`AnonymousSweepTest`、`UnmappedRequests`、`AttemptLimitsApiTest` (ログインなどの試行の回数の制限)、`AccountApiTest` (パスワードを変えるとほかのセッションが切れる)。
- 注入と XSS: CodeQL (Java、TypeScript、GitHub Actions)、ESLint の `vue/no-v-html`・`innerHTML`・`eval` の禁止、画面の CSP と枠への埋め込みの禁止 (`e2e/security-headers.spec.ts`)、API の CSP (`AttachmentApiTest`)、API のファジング。
- 依存: OSV-Scanner (Maven の依存と Docker イメージ)、`npm audit`、Dependabot。GitHub Actions がコミットの SHA で固定されていること (`scripts/check-ci-workflow.mjs`)。
- 秘密: GitHub の secret scanning と push protection (リポジトリの設定)、秘密の列はハッシュだけ (`DatabaseSchemaTest`)、API の応答にパスワードやハッシュの項目が無い (`ApiDescriptionTest`)、本番の設定 (`ProductionProfileTest`: 管理用のポート、HTTPS、Cookie の `Secure`)。

手で見ること。過去の記録 (docs/roadmap.md の「セキュリティの点検 (2026-12-01)」「OWASP の点検 (2026-12-01)」「セキュリティの自動検査の導入 (2026-12-06)」) で受け入れたことは、前提が変わっていなければ繰り返し報告しない。OWASP Top 10 (2025) の分類に沿って見る。

- A01 アクセス制御の不備:
  - 掃引のテストは `{}` の本文で送るので、書き込みの多くは入力の検査 (400) で止まり、認可まで届かない。書き込みの API に、ほかの組織のお客様・担当外のエージェント・ほかの主管部で 403 か 404 になる機能のテストがあるか。
  - 本文の中の ID (担当者、チーム、組織、資産、添付、承認者、参加者) を、パスの ID と同じ範囲に絞っているか。掃引は本文の ID を変えないので、ほかのサービスやほかの顧客のものを指せないかを読んで確かめる。
  - 画面の API を通らない入口 (メール、Webhook、アラートの受け口、スケジュール、SSE、CSV、AI と MCP のツール) が画面と同じ範囲か (phase-review の項目)。見せてはいけないものは 403 ではなく 404 か。
  - SSRF: 外部の URL へ要求を送る処理 (自動化の Webhook など) の宛先を誰が決められるか。
- A02 設定の不備: `application-prod.properties` と docs/production.md (管理用のエンドポイントの公開、エラーの詳細、`dev` プロファイルの既知のパスワードやトークンが本番で使われないこと)、CORS、`frontend/nginx.conf` のヘッダー、Cookie の属性、コンテナを root で動かしていないか。
- A03 ソフトウェアのサプライチェーン: GitHub Actions の `permissions` が最小か、`pull_request_target` や信頼できない入力を `run:` に埋め込んでいないか、スクリプトで取る外部のツールの版とハッシュの固定 (`scripts/osv-scanner.sh` の形)、Docker の元のイメージ、`npm audit` や Dependabot で見送ったものの理由。
- A04 暗号の不備: パスワードのハッシュの方式 (`PasswordEncoder`)、トークンの乱数 (`SecureRandom`) と長さ、トークンの比較、TLS と HSTS (docs/production.md)。
- A05 注入:
  - SQL: 値はすべて名前付きの引数 (`:name`) で渡す。SQL をつなぐ所を `git grep -nE '" *\+ *[a-z]\w*|[a-z]\w* *\+ *"' -- 'backend/src/main/**/infrastructure/*.java'` で挙げ、つなぐのが定数か、enum の `switch` や決まった対応表から選んだ列の名前だけかを確かめる (並べ替えの列を利用者の文字列から作らない)。`LIKE` に渡す値の `%`・`_`・`\` のエスケープ。
  - XSS: 利用者の文字列を HTML として描く所 (Markdown の記事、お知らせ、メールのテンプレートの差し込み) のエスケープとサニタイズ、`href` に入れる利用者の URL を http/https に限っているか、CSV の数式の注入 (`=`・`+`・`-`・`@` で始まる値)。
  - CSRF: Cookie で認証する API の状態を変える要求に、CSRF のトークンが要るか (`SecurityConfiguration`)。CodeQL の `java/spring-disabled-csrf-protection` を却下した理由 (トークンや秘密の URL で認証する経路) が今も成り立つか。
  - メールのヘッダー (件名、宛先の改行)、ログ (改行)、パス (`..`)、ファイルのアップロード (種類の検査、`Content-Disposition: attachment`、`nosniff`)、XML やデシリアライズを使う所。
- A06 安全でない設計: 業務の規則を飛ばせる手順 (承認を経ずに状態を進める、参加者や共有の追加で見られる人を広げる)、大きさや件数の上限の無い入力、外部に送る通知が見せてはいけない内容を含まないか。
- A07 認証の不備: パスワードの再設定とアカウントの準備のトークンの期限と 1 回限り、セッションの期限、応答の違いでアカウントの有無が分かる所、OAuth と MCP のクライアントの登録と認可コードの扱い。
- A08 ソフトウェアとデータの完全性: 外部から受ける Webhook・アラート・メールの真正性 (秘密の URL、送り主の確かめ方)、デプロイの手順 (docs/demo.md) が取るイメージと秘密の扱い。
- A09 ログとアラートの不備: 管理者の設定変更が監査ログに残るか、ログインの失敗や回数の制限が記録されるか。ログにパスワード・トークン・Cookie・本文の個人情報を出していないか (`git grep -nE 'log\.(trace|debug|info|warn|error)\(' -- backend/src/main` の引数を見る)。
- A10 例外の扱い: `ApiExceptionHandler` が 500 で内部の情報 (スタックトレース、SQL、クラスの名前) を返さないか。権限の確認や外部の呼び出しが例外で失敗したときに、許可する側に倒れていないか。
- 秘密の漏洩: リポジトリと履歴に秘密が無いこと (secret scanning の警告、`.gitignore` の `.env` や鍵)、フロントエンドのビルドに秘密が入らないこと (`VITE_` で始まる環境変数は画面に埋め込まれる)、API の応答・エラー・監査ログ・メール・CI のログに秘密やハッシュ、ほかの人のメールアドレスなどの個人情報が出ないこと。
- その他: 依存の脆弱性の見送り (`.github/dependabot.yml` の無視、`npm audit` の扱い) の再開の条件、セキュリティのヘッダーの値が docs/production.md と合うか、管理者だけが使える危険な操作 (一括の削除、ユーザーの権限の変更) が監査ログに残り、取り消せない操作に確認があるか。

### テスト

- 実行されないテスト: バックエンドのテストのクラスの名前が `*Test`・`*Tests`・`Test*` で終わらない/始まらないと Surefire が拾わない。`@Test` を持つのにその名前でないクラスが無いか。
- 失敗を期待するテスト (400・403・404) が意図した理由で失敗しているか (phase-review の項目)。
- 名前が同じで中身も同じテスト、別の層で同じことを確かめているだけのテスト。E2E は画面の流れ、API テストは権限と境界、ドメインのテストは計算と規則、の分担から外れていないか。
- 画面とメニューの項目に、それを開く E2E があるか。

### ドキュメント

- 文書が指すクラスやファイルが実在するか: `scripts/check-doc-references.mjs` が、README・AGENTS.md・docs/ (経緯の `roadmap.md`・`model-review.md`・`adr/` を除く)・このリポジトリのスキルを検査する。文章の中身 (動きの説明) は機械で確かめられないので読む。
- README の開発用データ (アカウント、トークン、サービスのキー、URL) が `backend/src/main/resources/db/dev/` と合っているか。メールアドレスやキーを grep で突き合わせる。
- 置き換えた ADR に「置き換えた」と書いてあるか。docs/ の手順書 (demo.md、production.md、copilot-studio.md) が今の設定の名前と合っているか。
- マニュアルと用語集が実際の画面と合っているか (phase-review の項目)。

### 表記の揺れ

- 画面の文言 (`frontend/src/**/messages.ts`、`manual-messages.ts`、`glossary-messages.ts`) で、同じものを指す別の言葉の数を数える。たとえば ログアウトとその別の呼び名、削除/消す、キャンセル/取り消す、ユーザー/利用者、お客様/顧客、担当者/エージェント、ステータス/状態、追加/作成/登録。ボタンや見出しの名前は 1 つにそろえ、説明の文章では文脈に合う言葉でよい (顧客企業、利用者など意図して分けた言葉は docs/model-review.md と用語集を確かめる)。
- そろえた言葉は `scripts/retired-words.mjs` に足し、古い言葉が戻ったら CI が落ちるようにする。説明の文章まで巻き込まないよう、ボタンの名前などに絞った形にする (例: 引用符で囲んだ短い文字列の「〜を消す」)。

## 4. 記録する

- docs/roadmap.md に「総点検 (日付)」の節を足し、見つけたこと、直したこと、足したチェックと、足さなかった理由を書く。
- DB とセキュリティで見つけたものは、重大さ (高・中・低) と、直したか、受け入れたか (ユーザーの判断が要るものは推奨を添えて確かめる) を分けて書く。
- 文書とコードの食い違いは、どのファイルのどの記述がどう違ったかをユーザーに報告する (AGENTS.md「ドキュメントと実装の乖離」)。
- 1 つの PR にまとめ、CI が通ったらマージする (AGENTS.md「PR の進め方」)。
