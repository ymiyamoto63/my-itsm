# my-jsm

Jira Service Management のクローン。構成とルールは README.md と docs/architecture.md を参照。

## コミット前に必ず通すこと

- バックエンド: `cd backend && ./gradlew spotlessApply check` (テストに Docker が必要)
- フロントエンド: `cd frontend && npm run format && npm run check`

## ルール

- チェックを通すためにルールを無効化したり、`@SuppressWarnings`・`eslint-disable`・ArchUnit の除外を足したりしない。必要なら理由を書いてユーザーに確認する。
- 新しいコードは docs/architecture.md のパッケージ / ディレクトリ構成に置く。
- DB の変更は Flyway のマイグレーションを新規追加する。適用済みのファイルは編集しない。
