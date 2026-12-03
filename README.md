# my-itsm

## 構成

| サービス | 中身 | ポート |
| --- | --- | --- |
| `web` | Vue 3 + Vite でビルドした静的ファイルを nginx で配信。`/t/<スラッグ>/api/` と `/actuator/health` を `backend` へ転送 | `8080` |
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

http://localhost:8080/t/sample/ を開くとログイン画面が表示されます。

URL の `/t/<スラッグ>/` がテナント (サービスデスクを使う顧客) を選びます。本番では `app.tenant.domain` (環境変数 `APP_TENANT_DOMAIN`) にドメインを設定すると、`<スラッグ>.<ドメイン>` のサブドメインでテナントを選び、`/t/` は使いません。テナントの無い `/api/` (運営者の API と、画面がテナントの有無を確かめる `/api/context` を除く) と、知らないテナントや停止中のテナントは 404 になります。

テナントの無い URL (開発では http://localhost:8080/、本番ではドメインそのもの) は、運営者の画面 (`/operator`) です。運営者はテナントを作って最初の管理者を招待し、テナントを停止・再開します。最初の運営者は、起動時に `app.operator.email` と `app.operator.password` (環境変数 `APP_OPERATOR_EMAIL`・`APP_OPERATOR_PASSWORD`、パスワードは 10 文字以上) を設定すると、そのメールアドレスの運営者がいなければ作られます。開発用データの運営者は `operator@example.com` (パスワードは `password`) です。

compose と `spring-boot:test-run` は `dev` プロファイルで起動し、開発用アカウントを投入します。パスワードはすべて `password` です。

| メールアドレス | ロール |
| --- | --- |
| `admin@example.com` | 管理者 |
| `agent@example.com` | エージェント |
| `customer@example.com` | 顧客 |
| `customer2@example.com` | 顧客 (組織での共有を試すための 2 人目) |
| `customer3@example.com` | 顧客 (サービスアカウント「大阪」だけに所属) |

サービスアカウントの分離を試すため、`sample` (サンプル商事) には既定のサービスアカウントのほかに「大阪」があります。`agent@example.com` は両方に、`customer3@example.com` は「大阪」だけに所属します。

テナントの分離を試すための 2 つ目のテナント `beta` (http://localhost:8080/t/beta/) もあります。`admin@example.com`・`agent@example.com`・`customer@example.com` (パスワードは `password`) が、`sample` とは別のアカウントとして入っています。

開発用データでは、IT ヘルプデスクがメールを `it@support.my-itsm.example` で受け付けます。本番ではメールの中継サービスから `POST /t/<スラッグ>/api/inbound-mail` に生のメールを転送し、`app.inbound-mail.token` (環境変数 `APP_INBOUND_MAIL_TOKEN`) と同じトークンを `Authorization: Bearer` で送らせます。`app.inbound-mail.domain` (環境変数 `APP_INBOUND_MAIL_DOMAIN`) に受信のドメイン (例: `mail.my-itsm.example`) を設定すると、受付アドレスは各テナントの `@<スラッグ>.<受信のドメイン>` で終わるものに限られ、中継サービスはすべてのメールをテナントの無い `POST /api/inbound-mail` に転送できます (宛先のドメインでテナントを決め、どのテナントにも当たらないメールは無視します)。設定しないとき (開発用) は受付アドレスを自由に決められ、テナントの URL に転送します。`dev` プロファイルのトークンは `dev-inbound-mail-token` です。手で試す:

```bash
printf 'Message-ID: <1@example>\r\nFrom: customer@example.com\r\nTo: it@support.my-itsm.example\r\nSubject: PC が動かない\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n電源が入りません\r\n' \
  | curl -s -X POST http://localhost:8080/t/sample/api/inbound-mail \
      -H 'Authorization: Bearer dev-inbound-mail-token' -H 'Content-Type: message/rfc822' --data-binary @-
```

IT ヘルプデスクには、開発用の Webhook (`監視ツール (開発用)`) もあります。プロジェクトの設定の「Webhook」で作ると URL は一度だけ表示されますが、開発用のものは URL が決まっています。手で試す (`key` が同じ間は、依頼が解決されるまで同じ依頼にコメントが付きます):

```bash
curl -s -X POST http://localhost:8080/t/sample/api/webhooks/dev-monitoring-webhook \
  -H 'Content-Type: application/json' \
  -d '{"summary": "ディスクの空きが 5% 未満", "details": "db-01 の /var", "key": "disk-db-01"}'
```

IT ヘルプデスクには、開発用のアラートの受け口 (`監視ツールのアラート (開発用)`) もあります。届いたアラートは「アラート」の画面に出て、いまの当番にメールで知らせます。手で試す (`key` が同じ間は 1 つにまとめて回数を数え、`"resolved": true` でクローズします。確認されないままだと、エスカレーションの手順 (開発用データでは 15 分後に次の当番、30 分後に管理者全員) でほかの人にも知らせます):

```bash
curl -s -X POST http://localhost:8080/t/sample/api/alert-intake/dev-monitoring-alerts \
  -H 'Content-Type: application/json' \
  -d '{"summary": "CPU 使用率が 95% を超えた", "key": "cpu-web-01", "priority": "P2"}'
```

API はほかに、アカウントの画面で作る API トークンを `Authorization: Bearer` に付けても呼べます。

インターネットに公開してデモをする手順 (GitHub Codespaces、または手元の PC と Cloudflare のトンネル) は [docs/demo.md](docs/demo.md) にあります。

ソースの変更で自動的に再ビルドする:

```bash
docker compose watch
```

フロントエンドを HMR 付きで開発する (compose を起動した状態で):

```bash
cd frontend && npm install && npm run dev
```

Vite の開発サーバーは `/t/<スラッグ>/api` と `/actuator` を `http://localhost:8080` に転送します。

## テスト

バックエンド (Docker が必要。Testcontainers が PostgreSQL を起動します):

```bash
cd backend && ./mvnw verify
```

JDK 25 が必要です (`JAVA_HOME` を JDK 25 に向けてください)。Maven 本体は `./mvnw` が自動でダウンロードします。

ミューテーションテスト (すべてのクラスで 30 分ほどかかります。CI はフェーズの区切りで手動で起動したときと、ラベル `mutation-testing` を付けた PR でだけ流します。範囲の絞り方は [docs/architecture.md](docs/architecture.md)):

```bash
cd backend && ../scripts/fail-on-warnings.sh ./mvnw test-compile pitest:mutationCoverage
```

フロントエンド:

```bash
cd frontend && npm test
```

E2E (Playwright。compose で起動した http://localhost:8080 の `sample` テナント (`/t/sample/`) に対して実行します):

```bash
docker compose up --build --detach --wait
cd frontend && npx playwright install chromium && npm run e2e
```

E2E は、ブラウザのコンソールにエラーや警告が出たり、API が 4xx / 5xx を返したりすると失敗します。別の URL に対して実行するときは `E2E_BASE_URL` を指定します。

## 品質チェック

フォーマット、静的解析、アーキテクチャのルールは CI で強制します。内容は [docs/architecture.md](docs/architecture.md) を参照してください。

```bash
cd backend && ./mvnw spotless:apply verify
cd backend && ../scripts/fail-on-warnings.sh ./mvnw test-compile pitest:mutationCoverage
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
node scripts/check-product-names.mjs
node scripts/check-manual.mjs
node scripts/check-db-docs.mjs
```

CI では、これらのコマンドを `scripts/fail-on-warnings.sh` 経由で実行します。成功しても、出力に警告 (`WARN`、`WARNING`、`npm warn`、`[Vue warn]` など) やエラーがあれば失敗します。

## アーキテクチャ図

`floorplan/` に [floorplan](https://github.com/haydenschmitty/floorplan) のアーキテクチャ図の元データがあります。図を生成して開く:

```bash
node scripts/check-floorplan.mjs --write
node floorplan/serve.mjs --no-open
```

`--write` は DB 設計のページ `floorplan/db.html` (http://127.0.0.1:4378/db.html) も作ります。論理設計 (ER 図) と物理設計 (列、型、制約、索引) を、マイグレーションを使い捨ての PostgreSQL に適用したカタログから毎回作るので、Docker が要ります。DB 設計だけを作るときは `node scripts/write-db-design.mjs <出力先.html>` です。

`--no-open` はブラウザを自動で開かない指定です (WSL など `xdg-open` が無い環境では、これが無いと落ちます)。http://127.0.0.1:4378 を手で開くと、機能・ファイル・エンドポイントのつながりを拡大縮小しながら見られます。インターネットに公開する手順は [docs/demo.md](docs/demo.md) にあります。図は自動では更新されません。作り直すときは Claude Code の floorplan プラグイン (`.claude/settings.json` で有効) に「floorplan を更新して」と頼みます。

## DB マイグレーション

`backend/src/main/resources/db/migration/` に `V<番号>__<説明>.sql` を追加します。起動時に Flyway が適用します。適用済みのファイルは編集しないでください (`node scripts/check-migrations.mjs` と CI が検出します)。

すべての表は `tenant_id` 列を持ち、RLS で接続中のテナント (`app.tenant_id` の設定) の行だけを読み書きできます。表を足すマイグレーションでは、`tenant_id uuid NOT NULL DEFAULT current_setting('app.tenant_id')::uuid` 列、テナントの表への外部キー、`ENABLE`/`FORCE ROW LEVEL SECURITY`、ポリシー `tenant_isolation` を付け、ほかの表への外部キーと一意制約に `tenant_id` を含めます (`TenantSchemaTest` が検査します)。

開発用データは `backend/src/main/resources/db/dev/` の `R__dev_*.sql` (`dev` プロファイルだけ) で、内容が変わるたびに流し直されます。何度流しても同じ結果になるように書きます (`ON CONFLICT` など)。Flyway は繰り返し用のファイルを名前の順に流すので、ほかのファイルが行を足す表 (利用者の `R__dev_users.sql`、プロジェクトの `R__dev_service_projects.sql` など) を参照するファイルは、それより後になる名前にします (例: `R__dev_workplace_assets.sql`、`R__dev_service_projects_reply_templates.sql`)。`node scripts/check-dev-data-order.mjs` と CI が順序の誤りを検出します。名前を変えたファイルの古い記録は `dev` プロファイルでは無視します (`spring.flyway.ignore-migration-patterns`)。

## ローカル DB で backend だけ動かす

compose を使わずに、Testcontainers の PostgreSQL と Mailpit でバックエンドを起動できます (Mailpit の画面のポートは起動ログの `mailpit` コンテナで確認します):

```bash
cd backend && ./mvnw spring-boot:test-run
```

## 接続情報の変更

`.env.example` を `.env` にコピーして値を変更します。

DB には 2 つの利用者で接続します。Flyway は表の持ち主 (`POSTGRES_USER`) でマイグレーションを適用し、アプリは表を持たず行レベルセキュリティ (RLS) を迂回できない利用者 (`APP_DB_USER`) で接続します。アプリの利用者は `R__app_database_user.sql` が作り、パスワードと権限をそろえます。2 つに同じ名前を設定すると、マイグレーションが失敗します。
