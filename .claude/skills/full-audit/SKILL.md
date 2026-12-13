---
name: full-audit
description: リポジトリ全体の総点検 (アーキテクチャ、コード、DB、セキュリティ、ユニット・結合・E2E のテスト、ドキュメント、表記の揺れ)。ユーザーが総点検や全体の見直しを頼んだときに使う。フェーズの区切りの点検は phase-review スキル。
---

# 総点検

フェーズの区切りの点検 (phase-review スキル) は、そのフェーズで変えた所を中心に見る。総点検は、フェーズに関係なくリポジトリ全体を見直し、不要なもの、非効率な処理、過度な抽象化、過不足、DB の設計の誤り、セキュリティの不備、表記の揺れ、文書とコードの乖離を探す。

見つけた問題のうち、AGENTS.md「進め方」でチェックが要るもの (同じ種類が前にも起きた、または害が大きい) は、直すのと同じ PR で、同じ種類の誤りを機械的に見つけるチェック (lint・ArchUnit・テスト・`scripts/check-*.mjs`) を足し、そのチェックが元の誤りで落ちることを確かめる。機械で見つけられないものだけを phase-review スキルの点検項目に足す (AGENTS.md「進め方」)。

## 1. 基準をそろえる

- AGENTS.md「確かめ方」のチェックを、変えたファイルに絞らずすべて手元で通す (`backend` の `./mvnw verify`、`frontend` の `npm run check`、`node scripts/run-checks.mjs`)。
- 全クラスのミューテーションテストを main で手動で起動する (`gh api -X POST repos/<owner>/<repo>/actions/workflows/ci.yml/dispatches -f ref=main`)。時間がかかるので最初に起動し、ほかの点検と並べて進める。時間切れと、割合が 95% を下回った分の生き残りは直す。成功したら `node scripts/record-mutation-durations.mjs <run id>` で記録を更新する。
- main の CodeQL の開いた警告と、Security のタブで却下した警告の理由が今も成り立つか (認証の方式を変えたのに CSRF の警告を却下したまま、など)。
- main の CI と Deploy の直近の結果、開いたままの PR (Dependabot を含む)、依存の新しい版 (`npm outdated`、`./mvnw versions:display-dependency-updates`) を確かめる。外部の一時的な失敗 (Maven Central の 429 など) と、docs/decisions.md に理由を書いた見送りは除く。
- Dependabot の PR が開いたまま残っていない (CI が通れば自動でマージされるので、残っているのは CI が落ちたもの。原因を直すか、見送る理由と再開の条件を docs/decisions.md に書いて `.github/dependabot.yml` で無視する)。Dependabot はメジャーの更新を出さないので、`npm outdated` (frontend)、`./mvnw versions:display-dependency-updates versions:display-plugin-updates` (backend)、Docker イメージと GitHub Actions の新しい版を確かめ、上げられるものは上げる。docs/decisions.md に書いた見送りの再開の条件が満たされていないか

## 2. phase-review の項目を全体に当てる

phase-review スキルの項目を、「触れた領域なら見ること」も含めてすべて、直前のフェーズだけでなく全体に当てる。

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

db-review スキルの観点 (1〜9) と「このリポジトリでの手がかり」の手順で見る。db-review はレビューだけで変更しないが、総点検では見つけた問題を直し、再発防止のチェックを足す (この文書の冒頭)。指摘は db-review の出力形式 (重要度、確度、根拠、業務シナリオ、修正案、検証方法) で書く。

### セキュリティ

機械で確かめていること (1. の verify・E2E・CodeQL で落ちていなければよい):

- 認証と認可: ArchUnit (application のユースケースの権限の注釈、`@PreAuthorize` の直書きの禁止、AI と MCP のツールの `aiToolsReadOtherFeaturesAsTheAsker`)、`CustomerReachableUseCasesTest`、`AgentScopeCoverageTest`、`StewardCoverageTest`、`CustomerLeakTest`、`AgentLeakTest`、`AnonymousSweepTest`、`UnmappedRequests`、`AttemptLimitsApiTest` (ログインなどの試行の回数の制限)、`AccountApiTest` (パスワードを変えるとほかのセッションが切れる)。
- 注入と XSS: CodeQL (Java、TypeScript、GitHub Actions)、ESLint の `vue/no-v-html`・`innerHTML`・`eval` の禁止、画面の CSP と枠への埋め込みの禁止 (`e2e/security-headers.spec.ts`)、API の CSP (`AttachmentApiTest`)、API のファジング。
- 依存: OSV-Scanner (Maven の依存と Docker イメージ)、`npm audit`、Dependabot。GitHub Actions がコミットの SHA で固定されていること (`scripts/check-ci-workflow.mjs`)。
- 秘密: GitHub の secret scanning と push protection (リポジトリの設定)、秘密の列はハッシュだけ (`DatabaseSchemaTest`)、API の応答にパスワードやハッシュの項目が無い (`ApiDescriptionTest`)、本番の設定 (`ProductionProfileTest`: 管理用のポート、HTTPS、Cookie の `Secure`)。

手で見ること。docs/decisions.md で受け入れたことは、前提が変わっていなければ繰り返し報告しない。OWASP Top 10 (2025) の分類に沿って見る。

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

- 文書が指すクラスやファイルが実在するか: `scripts/check-doc-references.mjs` が、README・AGENTS.md・docs/ (計画と経緯の `roadmap.md` を除く)・このリポジトリのスキルを検査する。文章の中身 (動きの説明) は機械で確かめられないので読む。
- README の開発用データ (アカウント、トークン、サービスのキー、URL) が `backend/src/main/resources/db/dev/` と合っているか。メールアドレスやキーを grep で突き合わせる。
- docs/ の手順書 (demo.md、production.md、copilot-studio.md) が今の設定の名前と合っているか。
- マニュアルと用語集が実際の画面と合っているか (phase-review の項目)。

### 表記の揺れ

- 画面の文言 (`frontend/src/**/messages.ts`、`manual-messages.ts`、`glossary-messages.ts`) で、同じものを指す別の言葉の数を数える。たとえば ログアウトとその別の呼び名、削除/消す、キャンセル/取り消す、ユーザー/利用者、お客様/顧客、担当者/エージェント、ステータス/状態、追加/作成/登録。ボタンや見出しの名前は 1 つにそろえ、説明の文章では文脈に合う言葉でよい (顧客企業、利用者など意図して分けた言葉は docs/decisions.md の「モデル」と用語集を確かめる)。
- そろえた言葉は `scripts/retired-words.mjs` に足し、古い言葉が戻ったら CI が落ちるようにする。説明の文章まで巻き込まないよう、ボタンの名前などに絞った形にする (例: 引用符で囲んだ短い文字列の「〜を消す」)。

## 4. 記録する

- 見つけたこと、直したこと、足したチェックと、足さなかった理由を PR の説明に書く。直さずに受け入れたことは docs/decisions.md に書き、別の作業にしたものは docs/roadmap.md の「進行中・予定の作業」に足す。
- DB で見つけたものは db-review スキルの重要度 (リリース阻害・リリース前に対処推奨・改善候補)、セキュリティで見つけたものは重大さ (高・中・低) で分け、それぞれ直したか、受け入れたか (ユーザーの判断が要るものは推奨を添えて確かめる) を分けて書く。
- 文書とコードの食い違いは、どのファイルのどの記述がどう違ったかをユーザーに報告する (AGENTS.md「進め方」)。
- 1 つの PR にまとめ、CI が通ったらマージする (AGENTS.md「PR」)。
