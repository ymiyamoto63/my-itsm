# my-itsm

IT サービスマネジメント (ITSM) のサービスデスクです。提供する会社 (自社) 1 社が、多数の顧客企業に提供します。エージェントと管理者は自社のスタッフで、担当するサービスのすべての顧客の依頼を扱います。顧客企業 (とその部署) は「組織」で表し、お客様は自分の依頼、参加している依頼、自分の組織に共有された依頼だけを見られます。

| ドキュメント | 内容 |
| --- | --- |
| [docs/architecture.md](docs/architecture.md) | コードの構成と、CI が強制する品質チェック |
| [docs/roadmap.md](docs/roadmap.md) | フェーズの計画と進捗、各フェーズの設計 |
| [docs/db/README.md](docs/db/README.md) | DB の論理設計と物理設計 (ドメインごとのファイルの目次) |
| [docs/demo.md](docs/demo.md) | インターネットに公開してデモをする手順 (VM へのデプロイを含む) |
| [docs/production.md](docs/production.md) | 本番で動かすときの設定 (環境変数、HTTPS、死活監視、ログ) |
| [AGENTS.md](AGENTS.md) | 開発のルールと、コミット前に通すチェック (AI のコーディングエージェントが読む。`CLAUDE.md` はこれを読み込むだけ) |

機能と使い方は、アプリの「マニュアル」(`/manual`) と「用語集」(`/glossary`) で説明しています。

## 構成

| サービス | 中身 | ポート |
| --- | --- | --- |
| `web` | Vue 3 + Vite でビルドした静的ファイルを nginx で配信。`/api/` と死活監視の `/livez`・`/readyz` を `backend` へ転送 | `8080` |
| `backend` | Spring Boot 4 (Java 25) + Flyway + JDBC | 外部公開なし |
| `db` | PostgreSQL 18 | `127.0.0.1:5432` |
| `mailpit` | 開発用の SMTP サーバー。backend が送った通知メールを http://localhost:8025 で読める (外には送らない) | `127.0.0.1:8025` |

ブラウザからは `web` だけが見えます。フロントエンドと API が同じオリジンになるので CORS 設定は不要です。

## バージョンの方針

正確なバージョンは `backend/pom.xml`、`backend/.mvn/wrapper/maven-wrapper.properties`、`frontend/package.json`、`frontend/.node-version`、各 `Dockerfile`、`compose.yaml` で固定しています。Dependabot が毎週更新の PR を作ります。メジャーバージョンを上げるときは次の方針に従います。

| 対象 | 方針 |
| --- | --- |
| Java | LTS だけを使う |
| Node.js | LTS だけを使う。`.npmrc` の `engine-strict` により、`.node-version` と違う Node.js では `npm ci` が失敗する |
| Maven | 4.0 が正式版になるまで 3.9 系 |
| PostgreSQL | Flyway が対応を表明したメジャーバージョンまで |
| TypeScript | vue-tsc が対応したメジャーバージョンまで |

## 使い方

すべて起動する:

```bash
docker compose up --build
```

http://localhost:8080 を開くとログイン画面が表示されます。

ソースの変更で自動的に再ビルドする:

```bash
docker compose watch
```

フロントエンドを HMR 付きで開発する (compose を起動した状態で):

```bash
cd frontend && npm install && npm run dev
```

Vite の開発サーバーは `/api` と `/actuator` を `http://localhost:8080` に転送します。

インターネットに公開してデモをする手順 (GitHub Actions で VM にデプロイする、GitHub Codespaces、または手元の PC と Cloudflare のトンネル) は [docs/demo.md](docs/demo.md) にあります。

### 開発用データ

compose と `spring-boot:test-run` は `dev` プロファイルで起動し、開発用アカウントを投入します。パスワードはすべて `password` です。

| メールアドレス | ロール |
| --- | --- |
| `admin@example.com` | 管理者 |
| `agent@example.com` | エージェント (ネットワーク部の責任者で、ほかの主管部にも所属する) |
| `cloud@example.com` | エージェント (クラウド部の社員だけ。ほかの主管部のサービスが見えないことを試す) |
| `security@example.com` | エージェント (セキュリティ部の責任者だけ。自部門のサービスだけ設定を変えられることを試す) |
| `customer@example.com` | お客様 |
| `customer2@example.com` | お客様 (組織での共有を試すための 2 人目) |
| `customer3@example.com` | お客様 (別の会社の人として、ほかの組織の依頼が見えないことを試す) |

管理者 (`admin@example.com`) の API トークン `mitsm_dev-admin-api-token` も投入します (`Authorization: Bearer` で送る)。

開発用データには、顧客企業の組織として「サンプル商事」(`customer@example.com` と `customer2@example.com`) と「サンプル工業」(`customer3@example.com`) があります。

サービスは「ネットワーク」(キー `NET`)、「クラウド基盤」(`CLD`)、「セキュリティ」(`SEC`) と、主管部「システム管理部」の「このシステムへの問い合わせ」(`SYS`) の 4 つです。依頼の多くの例はネットワークにあります。

AI アシスタント: バックエンドの中で Claude を呼びます ([ADR 0004](docs/adr/0004-ai-assistant-runs-in-the-app-with-screen-authorization.md))。費用を Azure の請求にまとめるため、Microsoft Foundry の Claude のデプロイを使います。Foundry のリソース名を `app.assistant.claude.foundry-resource` (環境変数 `APP_ASSISTANT_CLAUDE_FOUNDRY_RESOURCE`) に、デプロイのキーを `app.assistant.claude.api-key` (`APP_ASSISTANT_CLAUDE_API_KEY`) に、デプロイ名を `app.assistant.claude.model` (`APP_ASSISTANT_CLAUDE_MODEL`、既定は `claude-sonnet-5-5`) に設定すると、`https://<リソース名>.services.ai.azure.com/anthropic` を呼びます。リソース名を空にすると Anthropic の API を直接呼びます。キーが空のあいだは「AI に接続されていません」と返します。デモのサーバーでは、サーバーの `.env` にこの 3 つを書き足して、バックエンドを起動し直します。

開発用データでは、ネットワークのサービスがメールを `net@support.my-itsm.example` で受け付けます。本番ではメールの中継サービスから `POST /api/inbound-mail` に生のメールを転送し、`app.inbound-mail.token` (環境変数 `APP_INBOUND_MAIL_TOKEN`) と同じトークンを `Authorization: Bearer` で送らせます。`dev` プロファイルのトークンは `dev-inbound-mail-token` です。手で試す:

```bash
printf 'Message-ID: <1@example>\r\nFrom: customer@example.com\r\nTo: net@support.my-itsm.example\r\nSubject: VPN がつながらない\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n朝から本社につながりません\r\n' \
  | curl -s -X POST http://localhost:8080/api/inbound-mail \
      -H 'Authorization: Bearer dev-inbound-mail-token' -H 'Content-Type: message/rfc822' --data-binary @-
```

ネットワークのサービスには、開発用の Webhook (`監視ツール (開発用)`) もあります。サービスの画面の「Webhook」で作ると URL は一度だけ表示されますが、開発用のものは URL が決まっています。手で試す (送るたびに依頼が 1 件できます。同じ異常の知らせをまとめるには、アラートの受け口を使います):

```bash
curl -s -X POST http://localhost:8080/api/webhooks/dev-monitoring-webhook \
  -H 'Content-Type: application/json' \
  -d '{"summary": "ディスクの空きが 5% 未満", "details": "db-01 の /var"}'
```

ネットワークのサービスには、開発用のアラートの受け口 (`監視ツールのアラート (開発用)`) もあります。届いたアラートは「アラート」の画面に出て、いまの当番にメールで知らせます。手で試す (`key` が同じ間は 1 つにまとめて回数を数え、`"resolved": true` で解決済みにします。確認されないままだと、エスカレーションの手順 (開発用データでは 15 分後に次の当番、30 分後に管理者全員) でほかの人にも知らせます):

```bash
curl -s -X POST http://localhost:8080/api/alert-intake/dev-monitoring-alerts \
  -H 'Content-Type: application/json' \
  -d '{"summary": "CPU 使用率が 95% を超えた", "key": "cpu-web-01", "priority": "P2"}'
```

API はほかに、アカウントの画面で作る API トークンを `Authorization: Bearer` に付けても呼べます。

AI のエージェントからは、MCP サーバー (`/api/mcp`、Streamable HTTP、状態を持たない) として使えます。ツールは、記事を探す (`search_articles`)、依頼を読む (`get_request`)、自分の依頼の一覧 (`list_my_requests`)、依頼のフォーム (`list_request_forms`) の読み取りと、依頼を作る (`create_request`)、依頼に返信する (`reply_to_request`) の書き込みです。どのツールも API トークンの持ち主として動き、その人が画面で見られるもの・できることだけを扱います。たとえば Claude Code からは次のようにつなぎます:

```bash
claude mcp add --transport http itsm http://localhost:8080/api/mcp \
  --header "Authorization: Bearer mitsm_dev-admin-api-token"
```

トークンを渡さずに URL だけを登録すると、エージェントは OAuth (認可コードと PKCE、動的クライアント登録) でつなぎます。`/api/mcp` の 401 が `/.well-known/oauth-protected-resource/api/mcp` を示し、そこから認可サーバーの情報 (`/.well-known/oauth-authorization-server`) をたどります。エージェントがブラウザでアプリの接続の画面 (`/oauth/authorize`) を開き、利用者が許可すると、アプリの名前の API トークンがエージェントに渡ります。画面の URL は `APP_BASE_URL` から作るので、手元で Vite (5173) から試すときは `APP_BASE_URL=http://localhost:5173` でバックエンドを起動します。

```bash
claude mcp add --transport http itsm http://localhost:8080/api/mcp
```

Copilot Studio からつなぐ手順は [docs/copilot-studio.md](docs/copilot-studio.md) にあります (Copilot Studio での確認待ち)。

## テスト

バックエンド (Docker が必要。Testcontainers が PostgreSQL を起動します):

```bash
cd backend && ./mvnw verify
```

JDK 25 が必要です (`JAVA_HOME` を JDK 25 に向けてください)。Maven 本体は `./mvnw` が自動でダウンロードします。

ミューテーションテスト (すべてのクラスで 30 分ほどかかります。コミットごとには流しません。CI はフェーズの区切りで手動で起動したときと、ラベル `mutation-testing` を付けた PR でだけ流します。範囲の絞り方は [docs/architecture.md](docs/architecture.md)):

```bash
cd backend && ../scripts/fail-on-warnings.sh ./mvnw test-compile pitest:mutationCoverage
```

フロントエンド:

```bash
cd frontend && npm test
```

E2E (Playwright。compose で起動した http://localhost:8080 に対して実行します):

```bash
docker compose up --build --detach --wait
cd frontend && npx playwright install chromium && npm run e2e
```

E2E は、ブラウザのコンソールにエラーや警告が出たり、API が 4xx / 5xx を返したりすると失敗します。別の URL に対して実行するときは `E2E_BASE_URL` を指定します。

API のファジング ([Schemathesis](https://schemathesis.readthedocs.io/)。`dev` プロファイルだけが出す API の仕様 `/api/openapi.json` から、想定外の値を含む要求を作って送り、500 が返るか、応答が仕様と食い違う (必須の項目が無い、null にならない項目が null など) と失敗します。CI は E2E の後に実行します):

```bash
pipx run --spec schemathesis==4.35.0 st run http://localhost:8080/api/openapi.json \
  --header "Authorization: Bearer mitsm_dev-admin-api-token" \
  --checks not_a_server_error,response_schema_conformance --max-examples 20 --workers 4 --seed 1 \
  --exclude-path /api/updates --exclude-path /api/inbound-mail
```

失敗した要求は、出力の `curl` で再現できます。

API の型: API の仕様を `docs/openapi.json` に置き、画面はそこから作った TS の型 (`frontend/src/shared/api/api-types.ts`) で、API のパス・パラメーター・本文と、応答を読む zod のスキーマが仕様に合うかを型チェックで確かめます。API を変えるとバックエンドの `ApiDescriptionTest` が落ちるので、そのテストが書き出した `backend/target/openapi.json` を `docs/openapi.json` にコピーし、`node scripts/check-api-types.mjs --write` で型を作り直します。

## 品質チェック

フォーマット、静的解析、アーキテクチャのルールは CI で強制します。内容は [docs/architecture.md](docs/architecture.md) を参照してください。コミットの前に次を通します (`check-db-docs.mjs` は Docker が必要です)。

```bash
cd backend && ./mvnw spotless:apply verify
cd frontend && npm run format && ../scripts/fail-on-warnings.sh npm run check
node scripts/check-no-comments.mjs
node scripts/check-migrations.mjs
node scripts/check-roadmap.mjs
node scripts/check-enum-sync.mjs
node scripts/check-upload-limits.mjs
node scripts/check-audit-fields.mjs
node scripts/check-ci-workflow.mjs
node scripts/check-table-ownership.mjs
node scripts/check-dev-data-order.mjs
node scripts/check-layout-pages.mjs
node scripts/check-invisible-characters.mjs
node scripts/check-conflict-markers.mjs
node scripts/check-retired-words.mjs
node scripts/check-product-names.mjs
node scripts/check-manual.mjs
node scripts/check-manual-labels.mjs
node scripts/check-model-review.mjs
node scripts/check-doc-references.mjs
node scripts/check-db-docs.mjs
node scripts/check-architecture-doc.mjs
node scripts/check-api-types.mjs
node scripts/check-agent-instructions.mjs
node scripts/check-bundle-size.mjs
```

CI は、バックエンドとフロントエンドのコマンドと、E2E の後のサーバーのログを `scripts/fail-on-warnings.sh` 経由で確かめます。成功しても、出力に警告 (`WARN`、`WARNING`、`npm warn`、`[Vue warn]` など) やエラーがあれば失敗します。

## アーキテクチャ図

`floorplan/` に [floorplan](https://github.com/haydenschmitty/floorplan) のアーキテクチャ図の元データがあります。図を生成して開く:

```bash
node scripts/check-floorplan.mjs --write
node floorplan/serve.mjs --no-open
```

`--write` は DB 設計のページ `floorplan/db.html` (http://127.0.0.1:4378/db.html) も作ります。論理設計 (ER 図) と物理設計 (列、型、制約、索引) を、マイグレーションを使い捨ての PostgreSQL に適用したカタログから毎回作るので、Docker が要ります。DB 設計だけを作るときは `node scripts/write-db-design.mjs <出力先.html>` です。

`--no-open` はブラウザを自動で開かない指定です (WSL など `xdg-open` が無い環境では、これが無いと落ちます)。http://127.0.0.1:4378 を手で開くと、機能・ファイル・エンドポイントのつながりを拡大縮小しながら見られます。インターネットに公開する手順は [docs/demo.md](docs/demo.md) にあります。図は自動では更新されません。作り直すときは Claude Code に floorplan プラグインを入れて (`claude plugin marketplace add haydenschmitty/floorplan && claude plugin install floorplan@floorplan`)、「floorplan を更新して」と頼みます。

## DB マイグレーション

`backend/src/main/resources/db/migration/` に `V<番号>__<説明>.sql` を追加します。起動時に Flyway が適用します。適用済みのファイルは編集しないでください (`node scripts/check-migrations.mjs` と CI が検出します)。

アプリケーションは、表を持たない専用の DB ユーザー (`spring.datasource.username`。マイグレーションは `spring.flyway.user`) で接続します。マイグレーションは表の持ち主のユーザーで適用し、専用のユーザーには `R__app_database_user.sql` で読み書きの権限だけを渡します (`DatabaseUserTest` が検査します)。

開発用データは `backend/src/main/resources/db/dev/` の `R__dev_*.sql` (`dev` プロファイルだけ) で、内容が変わるたびに流し直されます。何度流しても同じ結果になるように書きます (`ON CONFLICT` など)。Flyway は繰り返し用のファイルを名前の順に流すので、ほかのファイルが行を足す表 (利用者の `R__dev_users.sql`、サービスの `R__dev_services.sql` など) を参照するファイルは、それより後になる名前にします (例: `R__dev_workplace_assets.sql`、`R__dev_services_reply_templates.sql`)。`node scripts/check-dev-data-order.mjs` と CI が順序の誤りを検出します。名前を変えたファイルの古い記録は `dev` プロファイルでは無視します (`spring.flyway.ignore-migration-patterns`)。

## ローカル DB で backend だけ動かす

compose を使わずに、Testcontainers の PostgreSQL と Mailpit でバックエンドを起動できます (Mailpit の画面のポートは起動ログの `mailpit` コンテナで確認します):

```bash
cd backend && ./mvnw spring-boot:test-run
```

## 接続情報の変更

`.env.example` を `.env` にコピーして値を変更します。

DB には 2 つの利用者で接続します。Flyway は表の持ち主 (`POSTGRES_USER`) でマイグレーションを適用し、アプリは表を持たず、表の読み書きだけができる利用者 (`APP_DB_USER`) で接続します。アプリの利用者は `R__app_database_user.sql` が作り、パスワードと権限をそろえます。2 つに同じ名前を設定すると、マイグレーションが失敗します。
