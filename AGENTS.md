# my-itsm

AI のコーディングエージェント向けの、開発のルールとコミット前に通すチェック。複数のツールが読む共通のファイル名 `AGENTS.md` に置き、`CLAUDE.md` はこのファイルを読み込む 1 行 (`@AGENTS.md`) だけにする (`scripts/check-agent-instructions.mjs` が確かめる)。ルールはこのファイルに書く。


ITSM (IT サービスマネジメント) のサービスデスク。主要な ITSM 製品の機能を段階的にそろえ、より使いやすい UI を目指す。

- 構成と品質チェック: docs/architecture.md
- 計画と進捗: docs/roadmap.md。作業の区切りごとに更新する。載せるのは予定・進行中・見送りだけで、完了したフェーズは点検の後に消す
- 受け入れたことと見送り: docs/decisions.md
- 起動とテストの方法: README.md

## コミット前に必ず通すこと

- バックエンド: `cd backend && ./mvnw spotless:apply verify` (JDK 25 とテスト用の Docker が必要)
- バックエンドのミューテーションテストはコミットや PR ごとには流さない (重いため。ユーザーの指示、2026-12-03)。フェーズの完了時の点検で、CI を手動で起動 (`gh api -X POST repos/<owner>/<repo>/actions/workflows/ci.yml/dispatches -f ref=<ブランチ>`) してすべてのクラスを解析し、生き残りと時間切れ (`TIMED_OUT`) を 0 にしてから次のフェーズに進む。途中で確かめたい PR は、ラベル `mutation-testing` を付けると、その PR で変わった機能だけを解析する。手元では `cd backend && ../scripts/fail-on-warnings.sh ./mvnw test-compile pitest:mutationCoverage`
- フロントエンド: `cd frontend && npm run format && ../scripts/fail-on-warnings.sh npm run check` (ビルドまで含む。Node.js は `.node-version` のバージョン)
- リポジトリ全体の検査 (内容は docs/architecture.md の「リポジトリ全体のチェック」): `node scripts/check-no-comments.mjs`、`node scripts/check-migrations.mjs`、`node scripts/check-roadmap.mjs`、`node scripts/check-enum-sync.mjs`、`node scripts/check-upload-limits.mjs`、`node scripts/check-audit-fields.mjs`、`node scripts/check-ci-workflow.mjs`、`node scripts/check-table-ownership.mjs`、`node scripts/check-dev-data-order.mjs`、`node scripts/check-layout-pages.mjs`、`node scripts/check-invisible-characters.mjs`、`node scripts/check-conflict-markers.mjs`、`node scripts/check-retired-words.mjs`、`node scripts/check-product-names.mjs`、`node scripts/check-manual.mjs`、`node scripts/check-manual-labels.mjs`、`node scripts/check-model-review.mjs`、`node scripts/check-doc-references.mjs`、`node scripts/check-db-docs.mjs`、`node scripts/check-architecture-doc.mjs`、`node scripts/check-api-types.mjs`、`node scripts/check-agent-instructions.mjs`、`node scripts/check-bundle-size.mjs` (フロントエンドのビルドの後)
- 表や列を足したら、その表に行を足す機能のグループの設計書 (`docs/db/<グループ>.md`) の論理設計に実体と属性を書き、`node scripts/check-db-docs.mjs --write` (Docker が必要) で物理設計の節・ER 図・目次 (`docs/db/README.md`) を作り直す
- BOM やゼロ幅の文字は文字コードから組み立てる (フォーマッターが `\uFEFF` などのエスケープを文字に置き換え、`check-invisible-characters.mjs` が落ちる)
- マニュアルでは、例や画面に無い言葉を「」で囲まない (`check-manual-labels.mjs` が落ちる)
- 画面に関わる変更は E2E も: `cd frontend && npm run e2e` (README.md の手順)
- API を足したり、本文の形を変えたりしたら、API のファジングも (README.md の手順。CI は E2E の後に実行する)
- 警告も失敗として扱う。CI は `scripts/fail-on-warnings.sh` で出力に警告があれば落ちるので、手元でも警告を消してからコミットする

## ルール

- チェックを通すためにルールを無効化したり、`@SuppressWarnings`・`eslint-disable`・ArchUnit や PIT の除外を足したりしない。必要なら理由を書いてユーザーに確認する。
- 新しいコードは docs/architecture.md のパッケージ / ディレクトリ構成に置く。バックエンドもフロントエンドも機能 (feature) ごとに分け、機能は関係の深いもの同士をグループ (`servicedesk`、`platform` など。一覧は docs/architecture.md) にまとめる (ArchUnit と dependency-cruiser が、グループの外に置いた機能とグループ間の循環を検出する)。
- コードの健全性は、レビューや文章のルールより、lint・ArchUnit・テスト・CI などの決定論的なチェックで守る。問題を見つけたら、まずそれを検出するチェックを足して再発を防ぐ。決定論的に検出できないものだけを AGENTS.md などの文章で補う。
- 権限の確認は application 層で、`@AdminOnly`・`@StaffOnly`・`@SignedIn` (メールの受信は `@MailGatewayOnly`、ログインしていない人も使うものは `@Anyone`) で宣言する (ArchUnit が付け忘れと `@PreAuthorize` の直書きを検出する)。他人の依頼など、見せてはいけないものは 403 ではなく 404 を返す。
- ドメインモデルや DB のモデルを足す・変える・消す PR では、変えた所だけでなくモデル全体を見直し、重なった概念、要らない実体、過剰な複雑さ、呼び名の揺れを同じ PR で整理する。手順は model-review スキル。結果は `docs/model-review.md` に記録する (マイグレーションを足すか、`domain` の型を足す・消す・形を変えたのに新しい記録が無いと、`scripts/check-model-review.mjs` が CI を落とす)。利用者の目的を変える整理は、推奨を添えてユーザーに確かめる。
- DB の変更は Flyway のマイグレーションを新規追加する。適用済みのファイルは編集しない。外部キーには索引を付け、値の決まった列は名前が `_is_known` で終わる CHECK 制約にする (`DatabaseSchemaTest` が検査する)。

## エラーと発見の再発防止

- 作業中にエラーが出たとき、チェックが落ちたとき、点検やレビューで問題を見つけたときは、直すたびに「同じ種類の誤りを、もっと早く、機械的に見つけられないか」を考える。
- 見つけられるなら、直すのと同じ PR でチェック (lint・ArchUnit・テスト・CI のスクリプト) を足し、そのチェックが元の誤りで落ちることを確かめる。
- 機械的に見つけられないものは、phase-review スキルの点検項目に足す。
- 足したチェックと、足さなかった理由は PR の説明に書く。直さずに受け入れたことは docs/decisions.md に書く。
- 手元の環境だけの問題 (Docker が止まるなど) は対象にしない。

## フェーズの完了時の点検

各フェーズを終えたら、次のフェーズに進む前に phase-review スキルで全体を点検する。フェーズに関係なくリポジトリ全体を見直す総点検 (不要なもの、非効率、過度な抽象化、文書との乖離、表記の揺れ) は full-audit スキルの手順で行う。リリース前の DB 設計の重点レビュー (レビューだけで変更しない) は db-review スキルで行い、総点検の DB の点検も同じ観点で見る。

## マニュアル

- アプリの「マニュアル」(`/manual`) は、メニューの項目ごとに機能と使い方を説明する。本文は `frontend/src/app/manual-messages.ts` にあり、利用者のロールで開けるメニューの項目だけを表示する。
- 要件・設計・コードの変更で、機能や使い方 (画面、操作、できること、権限) が変わるときは、同じ PR でマニュアルも直す。設計の節には、マニュアルのどこをどう変えるかも書く。
- メニューの項目を足したら節を足す (`Record<NavRoute, …>` の型とテストが、節の漏れと余りを検出する)。画面やメニューを変えた PR と小フェーズを完了にする PR は、マニュアルを変えていないと `scripts/check-manual.mjs` が CI を落とす。「」で囲んだ画面の名前が画面にあるかは `scripts/check-manual-labels.mjs` が確かめる。文章が実際の動きと合っているかは機械では確かめられないので、phase-review スキルで点検する。
- 「用語集」(`/glossary`) は、画面で使う言葉を業務の領域 (サービスデスクの基本、依頼の対応、SLA、ITSM、当番とアラート、ナレッジ、資産、分析、自動化と連携、管理) ごとに説明する。本文は `frontend/src/app/glossary-messages.ts`。
- 新しい言葉 (機能、画面の項目、状態や種類の名前) を画面に出す変更は、同じ PR で用語集にも足す。ロール、ステータスの分類、作業の種類、サービスの画面の設定のタブ、メニューの項目の名前は、用語集に無いと `src/app/__tests__/glossary.spec.ts` が落ちる。それ以外の言葉の漏れと説明の正しさは phase-review スキルで点検する。
- 「機能仕様書」(`/functional-spec`) は、システム管理者と主管部の所属者向けに、機能ごとの権限、設定とその効果、状態の移り方、上限値、通知、運用の注意をまとめる。本文は `frontend/src/app/functional-spec.ts` で、スタッフだけが開ける。
- 機能 (画面、操作、権限、設定、状態の移り方、上限値、通知) を変える PR は、同じ PR で機能仕様書も直し、`functionalSpecWrittenOn` をその日付にする。

## コメント

- コードにはコメントを原則書かない。コメントは実装が変わっても検査されず、乖離するため。意図は名前、型、テストで表す。
- 例外は、それが無いと動かないもの (`/// <reference>` など) と、コードからは読み取れない外部の事情 (ライブラリの不具合の回避など) に限る。後者は 1 行で、`external:` で始める。`scripts/check-no-comments.mjs` がそれ以外のコメントを検出して CI を落とす。
- 既存のコードにコメントを見つけたら、触る範囲で削除し、必要な意図は名前やテストに移す。

## ドキュメントと実装の乖離

- README、docs/、AGENTS.md の記述とコードが食い違っていたら、コードを正として扱う。
- 乖離を見つけたら、どのファイルのどの記述がコードとどう違うかをユーザーに報告する。
- 報告したうえで、ドキュメントをコードに合わせて直す。コードの方が誤りに見える場合は、直す前にユーザーに確認する。

## フェーズの進め方

- 1 つの小フェーズ (6-3 など) を 1 つの PR にする。設計を決めたら docs/roadmap.md に「フェーズ X の設計」の節を書き (データ、API、権限、画面、マニュアル、受け入れたこと、開発用データ)、表の状態を「完了」に、「進行中・予定の作業」のチェックを付ける。フェーズの完了時の点検を終えたら、そのフェーズの行・内訳・設計の節・チェックの行を docs/roadmap.md から消す (phase-review スキルの「記録と片付け」)。
- 小フェーズの中の順序: マイグレーション → domain → application → infrastructure → web → API テスト・domain のテスト → フロントエンド → E2E → 開発用データ → マニュアル → ロードマップ。
- 機能の間の依存は一方向にする (ArchUnit が循環を検出する)。たとえば依頼と資産の結び付きは依頼の機能が持ち、資産の機能は依頼を知らない。
- ミューテーションテストの生き残りは `backend/target/pit-reports/mutations.xml` で確かめ、直したら `-DtargetClasses` で変更したクラスだけ再実行する。手元で PIT を実行している間はバックエンドのファイルを変更しない。
- 生き残りが「到達しない分岐」や「結果の変わらない戻り値」なら、テストを足すより先にコードの冗長さを消す。

## PR の進め方

- 作業ブランチで PR を作り、CI がすべて通ったら確認なしにマージしてよい (squash)。マージの判断は `CI passed` のチェックで、PR の最新のコミット (head) に対して確かめる。古いコミットの `CI passed` の失敗は、新しいコミットを push して取り消されたもの (cancelled) なので無視してよい。
- マージ後は main から作業ブランチを作り直して次の作業に進む: `git fetch origin main && git checkout -B <作業ブランチ> origin/main && git push --force-with-lease origin <作業ブランチ>`。
- ほかのスレッドが同時に main を更新する。PR が衝突したら main をマージして解消する (rebase や force-push はしない)。
