# my-jsm

## 構成

| サービス | 中身 | ポート |
| --- | --- | --- |
| `web` | Vue 3 + Vite でビルドした静的ファイルを nginx で配信。`/api/` と `/actuator/health` を `backend` へ転送 | `8080` |
| `backend` | Spring Boot 4 (Java 25) + Flyway + JDBC | 外部公開なし |
| `db` | PostgreSQL 18 | `127.0.0.1:5432` |

ブラウザからは `web` だけが見えます。フロントエンドと API が同じオリジンになるので CORS 設定は不要です。

## バージョン

| 対象 | バージョン | 備考 |
| --- | --- | --- |
| Java | 25 (LTS) | 最新は 27 だが非 LTS のため LTS を採用 |
| Spring Boot | 4.2.0 | |
| Maven | 3.9.16 | Maven Wrapper (`./mvnw`) で固定。4.0 は RC のため 3.9 系 |
| Flyway | 13.13 (Spring Boot 管理) | |
| Testcontainers | 2.0.x (Spring Boot 管理) | |
| PostgreSQL | 18.7 | 19.0 は Flyway が未検証のため 18 系 |
| Node.js | 26 (LTS) | |
| Vue | 3.5.46 | |
| Vite | 8.4.0 | |
| Vitest | 5.1.2 | |
| TypeScript | 6.0.3 | 7.0 は vue-tsc 3.3 が未対応のため 6 系 |
| nginx | 1.31 | |

## 使い方

すべて起動する:

```bash
docker compose up --build
```

http://localhost:8080 を開くとログイン画面が表示されます。

compose と `spring-boot:test-run` は `dev` プロファイルで起動し、開発用アカウントを投入します。パスワードはすべて `password` です。

| メールアドレス | ロール |
| --- | --- |
| `admin@example.com` | 管理者 |
| `agent@example.com` | エージェント |
| `customer@example.com` | 顧客 |

ソースの変更で自動的に再ビルドする:

```bash
docker compose watch
```

フロントエンドを HMR 付きで開発する (compose を起動した状態で):

```bash
cd frontend && npm install && npm run dev
```

Vite の開発サーバーは `/api` と `/actuator` を `http://localhost:8080` に転送します。

## テスト

バックエンド (Docker が必要。Testcontainers が PostgreSQL を起動します):

```bash
cd backend && ./mvnw verify
```

JDK 25 が必要です (`JAVA_HOME` を JDK 25 に向けてください)。Maven 本体は `./mvnw` が自動でダウンロードします。

ミューテーションテスト (数分かかります):

```bash
cd backend && ./mvnw test-compile pitest:mutationCoverage
```

フロントエンド:

```bash
cd frontend && npm test
```

## 品質チェック

フォーマット、静的解析、アーキテクチャのルールは CI で強制します。内容は [docs/architecture.md](docs/architecture.md) を参照してください。

```bash
cd backend && ./mvnw spotless:apply verify   # フォーマット修正 + すべてのチェックとテスト
cd frontend && npm run format && npm run check
```

## DB マイグレーション

`backend/src/main/resources/db/migration/` に `V<番号>__<説明>.sql` を追加します。起動時に Flyway が適用します。適用済みのファイルは編集しないでください。

## ローカル DB で backend だけ動かす

compose を使わずに、Testcontainers の PostgreSQL でバックエンドを起動できます:

```bash
cd backend && ./mvnw spring-boot:test-run
```

## 接続情報の変更

`.env.example` を `.env` にコピーして値を変更します。
