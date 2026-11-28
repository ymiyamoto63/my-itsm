# my-jsm

Jira Service Management のクローン。JSM の機能を段階的に再現する。UI は JSM に似せず、より使いやすいものを目指す。

- 構成と品質チェック: docs/architecture.md
- 計画と進捗: docs/roadmap.md。作業の区切りごとに更新する
- 起動とテストの方法: README.md

## 技術スタック

- バックエンド: Spring Boot 4 / Java 25 / Maven (Gradle は使わない) / Spring JDBC (`JdbcClient`) / Flyway / PostgreSQL 18 / Spring Security (セッション Cookie、CSRF)
- フロントエンド: Vue 3 / Vite / TypeScript / vue-router / TanStack Query / zod / Tailwind CSS / Reka UI / vue-i18n (日本語)
- テスト: JUnit + Testcontainers + MockMvcTester、PIT、Vitest。画面の動作は Playwright で確かめる

## コミット前に必ず通すこと

- バックエンド: `cd backend && ./mvnw spotless:apply verify` (JDK 25 とテスト用の Docker が必要)
- バックエンドのミューテーションテスト: `cd backend && ./mvnw test-compile pitest:mutationCoverage`。生き残ったミュータントは 0 件でなければならない
- フロントエンド: `cd frontend && npm run format && npm run check` (Node.js は `.node-version` のバージョン)
- コメントの検査: `node scripts/check-no-comments.mjs`
- 画面に関わる変更は E2E も: `cd frontend && npm run e2e` (README.md の手順)
- 警告も失敗として扱う。CI は `scripts/fail-on-warnings.sh` で出力に警告があれば落ちるので、手元でも警告を消してからコミットする

## ルール

- チェックを通すためにルールを無効化したり、`@SuppressWarnings`・`eslint-disable`・ArchUnit や PIT の除外を足したりしない。必要なら理由を書いてユーザーに確認する。
- 新しいコードは docs/architecture.md のパッケージ / ディレクトリ構成に置く。バックエンドもフロントエンドも機能 (feature) ごとに分ける。
- コードの健全性は、レビューや文章のルールより、lint・ArchUnit・テスト・CI などの決定論的なチェックで守る。問題を見つけたら、まずそれを検出するチェックを足して再発を防ぐ。決定論的に検出できないものだけを CLAUDE.md などの文章で補う。
- 権限の確認は application 層で、`@AdminOnly`・`@StaffOnly`・`@SignedIn` (メールの受信は `@MailGatewayOnly`) で宣言する (ArchUnit が付け忘れと `@PreAuthorize` の直書きを検出する)。他人の依頼など、見せてはいけないものは 403 ではなく 404 を返す。
- DB の変更は Flyway のマイグレーションを新規追加する。適用済みのファイルは編集しない。外部キーには索引を付け、値の決まった列は名前が `_is_known` で終わる CHECK 制約にする (`DatabaseSchemaTest` が検査する)。

## フェーズの完了時の点検

各フェーズを終えたら、次のフェーズに進む前に全体を点検する。問題を見つけたら、できるだけ決定論的なチェック (lint・ArchUnit・テスト・CI) で再発を防ぐ。難しいものだけ文章で補う。

- 余計なコードやコメントがない
- ドキュメントと実装が一致している
- テストに過不足がない
- アーキテクチャの構造に問題がない
- エラーや警告がない
- 過度な抽象化や、将来を見越しすぎた汎用化がない (DRY の原則とのバランス)
- データベースの設計が破綻していない
- その他、全体を見て気になる点

## アーキテクチャ図 (floorplan)

- `floorplan/` に [floorplan](https://github.com/haydenschmitty/floorplan) で作ったアーキテクチャ図を置く。リポジトリに入れるのは手で書く元データ (`floorplan/architecture.json` と `floorplan/descriptions/*.json`) だけで、生成物 (`index.html`、`graph.json` など) は入れない。floorplan は自分のフォルダを丸ごと無視するので、元データは `git add -f` で追加する。
- 図はユーザーが明示的に頼んだときだけ作り直す。アーキテクチャが変わっても、頼まれていなければ図は更新しないし、図が古いことを理由に作業を止めない。CI も図の鮮度を検査しない。
- 作り直すときは floorplan スキルに「floorplan を更新して」と頼み、最後に `node scripts/check-floorplan.mjs` で、すべてのファイルとエンドポイントが部品に入り説明があることを確かめる。

## コメント

- コードにはコメントを原則書かない。コメントは実装が変わっても検査されず、乖離するため。意図は名前、型、テストで表す。
- 例外は、それが無いと動かないもの (`/// <reference>` など) と、コードからは読み取れない外部の事情 (ライブラリの不具合の回避など) に限る。後者は 1 行で、`external:` で始める。`scripts/check-no-comments.mjs` がそれ以外のコメントを検出して CI を落とす。
- 既存のコードにコメントを見つけたら、触る範囲で削除し、必要な意図は名前やテストに移す。

## ドキュメントと実装の乖離

- README、docs/、CLAUDE.md の記述とコードが食い違っていたら、コードを正として扱う。
- 乖離を見つけたら、どのファイルのどの記述がコードとどう違うかをユーザーに報告する。
- 報告したうえで、ドキュメントをコードに合わせて直す。コードの方が誤りに見える場合は、直す前にユーザーに確認する。

## PR の進め方

- 作業ブランチで PR を作り、CI がすべて通ったら確認なしにマージしてよい (squash)。
- マージ後は main から作業ブランチを作り直して次の作業に進む。
