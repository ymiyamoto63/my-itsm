# アーキテクチャと品質チェック

コードの構造と書き方のルールは、レビューではなく機械的なチェックで守ります。ルールに反したコードは CI が落ちるので、main に入りません。

## バックエンドのパッケージ構成

```
com.example.backend
├── BackendApplication.java        起動クラスと全体設定
├── shared/                        全機能で共有する部品 (どの機能にも依存しない)
└── <feature>/                     機能ごとのパッケージ (例: request, queue, portal)
    ├── web/                       HTTP: Controller、リクエスト / レスポンスの型
    ├── application/               ユースケース、トランザクション境界
    ├── domain/                    業務モデル (Spring・DB・HTTP に依存しない Java)
    └── infrastructure/            JDBC など外部とのやり取り
```

依存の向きは `web → application → domain ← infrastructure` です。`infrastructure` は `application` が定義するインターフェースを実装してもかまいません。

`ArchitectureTest` (ArchUnit) が以下を検査します。

| ルール | 内容 |
| --- | --- |
| レイヤー | `web` と `infrastructure` はどのレイヤーからも参照されない。`application` は `web` と `infrastructure` からのみ、`domain` は他の3レイヤーから参照される |
| domain の純粋さ | `domain` は Spring、Servlet、JDBC に依存しない |
| HTTP は web のみ | `org.springframework.web`、`org.springframework.http`、`jakarta.servlet` は `web` だけが使う |
| SQL は infrastructure のみ | `org.springframework.jdbc`、`java.sql`、`javax.sql` は `infrastructure` だけが使う |
| トランザクション | `@Transactional` は `application` だけに付ける |
| 配置 | `@RestController` は `web` に置き、名前は `...Controller`。`@Repository` は `infrastructure` に置く |
| 機能間 | 機能パッケージ同士に循環依存がない。他の機能の `web` と `infrastructure` は参照しない |
| shared | `shared` はどの機能にも依存しない |
| 書き方 | フィールドインジェクション、`System.out`/`System.err`、汎用例外の throw、`java.util.logging`、`java.util.Date`/`Calendar`/`java.sql.Timestamp`、public な非 final フィールドを禁止 |

## バックエンドのその他のチェック

- **Spotless** (palantir-java-format): フォーマット。`./gradlew spotlessApply` で自動修正。
- **javac `-Xlint:all -Werror`**: コンパイラ警告はすべてエラー。
- **Error Prone**: よくあるバグのパターンを検出。
- **NullAway** (JSpecify): `com.example.backend` 配下はすべて非 null が既定。null になりうる値には `org.jspecify.annotations.Nullable` を付ける。

## フロントエンドの構成

```
src/
├── main.ts          エントリポイント
├── app/             アプリ全体: ルート部品、ルーター、グローバルな設定
├── pages/<page>/    画面 (ルート) ごと
├── features/<name>/ 機能ごと (チケット作成フォーム、キュー一覧など)
└── shared/          UI 部品、API クライアント、ユーティリティ
```

import できる向きは `app → pages → features → shared` だけです。`dependency-cruiser` (`.dependency-cruiser.mjs`) が以下を検査します。

- 循環 import、どこからも import されないファイル、解決できない import
- `package.json` にないパッケージ、アプリのコードからの devDependencies やテストコードの import
- `shared` から上位への import、`features` から `pages`/`app` への import、`pages` から `app` への import
- 別の feature 同士、別の page 同士の import

## フロントエンドのその他のチェック

- **Prettier**: フォーマット。`npm run format` で自動修正。
- **ESLint**: typescript-eslint の strict-type-checked と stylistic-type-checked、eslint-plugin-vue の recommended。警告も 0 件でなければ失敗。
- **vue-tsc**: 型チェック (`noUncheckedIndexedAccess` 有効)。
- **knip**: 使われていないファイル、export、依存パッケージ。

## CI

`.github/workflows/ci.yml` が pull request と main への push で動きます。

| ジョブ | 内容 |
| --- | --- |
| Backend | `./gradlew check` (Spotless、Error Prone、NullAway、ArchUnit、Testcontainers を使うテスト) |
| Frontend | format、lint、型チェック、import ルール、未使用コード、テスト、ビルド |
| Docker images build | `docker compose build` |
| CI passed | 上の3つがすべて成功したときだけ成功。ブランチ保護の必須チェックにはこれを1つ指定する |

依存パッケージ、GitHub Actions、Docker イメージの更新は Dependabot が毎週 PR を作ります。
