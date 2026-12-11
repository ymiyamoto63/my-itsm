# アーキテクチャと品質チェック

コードの構造と書き方のルールは、レビューではなく機械的なチェックで守ります。ルールに反したコードは CI が落ちるので、main に入りません。

## バックエンドのパッケージ構成

```
com.example.backend
├── BackendApplication.java        起動クラスと全体設定
├── shared/                        全機能で共有する部品 (どの機能にも依存しない)。権限のアノテーションは shared/application
└── <group>/                       関係の深い機能をまとめたグループ (下の表)
    └── <feature>/                 機能ごとのパッケージ (例: platform/identity, servicedesk/request)
        ├── web/                   HTTP: Controller、リクエスト / レスポンスの型
        ├── application/           ユースケース、トランザクション境界
        ├── domain/                業務モデル (Spring・DB・HTTP に依存しない Java)
        └── infrastructure/        JDBC など外部とのやり取り
```

機能は次のグループに分けます。グループの間の依存も一方向で、表の上のグループは下のグループに依存しません (`platform` がいちばん下)。フロントエンドも同じグループ名 (ケバブケース) で `src/features/<group>/<feature>/` に置きます。

| グループ | 内容 | バックエンドの機能 | フロントエンドの機能 |
| --- | --- | --- | --- |
| `analytics` | 分析と監査、スタッフの仕事のまとめ | report, csvexport, worklog, audit, monthlyreport | report, work-log, audit-log, my-work, monthly-report |
| `integration` | 自動化と連携、AI アシスタントの同期、AI のエージェント向けの MCP サーバー | automation, notification, intake, assistant, mcp | (画面はサービスの画面の設定のタブにある) |
| `alerting` | 当番とアラート | oncall, alert | on-call, alert |
| `itsm` | 変更・問題・重大インシデント・お客様へのお知らせ | change, problem, majorincident, affectedservice, requestannouncement, maintenancewindow | change, problem, major-incident, request-announcement, maintenance-window |
| `servicedesk` / `service-desk` | 依頼の受付と対応、主管部の配布ファイル (公開の承認を変更の依頼で通す)、不在の間の承認の代理、過去の問い合わせの取り込み、メールの共有先 | request, requestmove, approver, delegation, mailcopy, commentedit, replyapproval, onbehalf, replytemplate, stafffield, task, triage, routing, bulk, link, savedfilter, requestarticle, satisfaction, sla, intakeservice, servicefile, requestimport | request, queue, portal, approver, on-behalf, reply-template, staff-field, task, triage, service-file |
| `selfservice` / `self-service` | ナレッジ、ヘルプセンター、お知らせ | knowledge, helpcenter, announcement | knowledge, help-center, announcement |
| `configuration` | サービス、契約、資産 | servicecatalog, contract, asset | service-catalog, contract, asset |
| `platform` | 利用者、組織、主管部、サービス、チーム、ワークフロー、ブランド、AI アシスタント | identity, organization, department, itservice, team, workflow, branding | auth, user-admin, organization, department, it-service, it-service-admin, team, branding, assistant |

機能を足すときは、内容の合うグループに置きます。合うグループがなければグループを足し、この表に書きます。

依存の向きは `web → application → domain ← infrastructure` です。`infrastructure` は `application` が定義するインターフェースを実装してもかまいません。

`ArchitectureTest` (ArchUnit) が以下を検査します。

| ルール | 内容 |
| --- | --- |
| レイヤー | `web` と `infrastructure` はどのレイヤーからも参照されない。`application` は `web`、`infrastructure` と、他の機能の `application` からのみ、`domain` は他の3レイヤーから参照される (同じレイヤー同士の参照は許す) |
| domain の純粋さ | `domain` は Spring、Servlet、JDBC に依存しない |
| HTTP は web のみ | `org.springframework.web`、`org.springframework.http`、`jakarta.servlet` は `web` だけが使う |
| SQL は infrastructure のみ | `org.springframework.jdbc`、`java.sql`、`javax.sql` は `infrastructure` だけが使う |
| トランザクション | `@Transactional` は `application` だけに付ける |
| 権限 | `application` の `@Service` の public メソッドは、クラスかメソッドに `@AdminOnly`・`@StaffOnly`・`@SignedIn`・`@MailGatewayOnly`・`@Anyone` (`shared/application`) のどれかが必要。`@Anyone` はログインしていない人も呼べる (招待のリンクなど)。`@PreAuthorize` を直接書けるのはこれらの定義だけ |
| web から application へ | `web` が使える `application` の Bean は `@Service` だけ。`@Component` には権限のアノテーションが無いので、コントローラから呼ぶと権限の確認を飛ばしてしまう |
| サービスの呼び出し | `@Service` の public でないメソッドは、そのクラスの中からだけ呼ぶ。ほかの Bean が持つのは Spring のプロキシで、public でない呼び出しは本体に届かない。共有する処理は `@Component` に移す |
| 配置 | `@RestController` は `web` に置き、名前は `...Controller`。`@Repository` は `infrastructure` に置く |
| グループと機能 | 機能のクラスは `<group>.<feature>.<layer>` (`web`・`application`・`domain`・`infrastructure`) に置く (`shared` と起動クラスを除く) |
| 機能間 | 機能パッケージ同士とグループ同士に循環依存がない。他の機能の `web` と `infrastructure` は参照しない |
| 機能の大きさ | 1 つの機能のクラス (入れ子のクラスと `package-info` を除く) は 100 個まで。超える前に機能を分ける |
| shared | `shared` はどの機能にも依存しない |
| 戻り値 | `application` のパッケージには `package-info.java` で `@CheckReturnValue` (Error Prone) を付ける。ユースケースやポートの戻り値を捨てるとコンパイルが失敗する。捨ててよい戻り値のメソッドには `@CanIgnoreReturnValue` を付け、呼び出し側が使わない戻り値はメソッドを `void` にする |
| 時刻 | 今の時刻は `Clock` の Bean (`shared/application/ClockConfiguration`) から取る。`Instant.now()` や `LocalDate.now(zone)` など、`Clock` を受け取らない `java.time` の `now`、`Clock.systemUTC()` などのシステムの時計、`System.currentTimeMillis()` を `ClockConfiguration` の外で呼ぶと失敗する。テストは `TestClock` (`ApiTest` の `time`) で時刻を進め、期限や期間の境界を確かめる。テストの前に実際の時刻へ戻す |
| 書き方 | フィールドインジェクション、`System.out`/`System.err`、汎用例外の throw、`java.util.logging`、`java.util.Date`/`Calendar`/`java.sql.Timestamp`、public な非 final フィールドを禁止 |

## バックエンドのその他のチェック

- **Spotless** (palantir-java-format): フォーマット。`./mvnw spotless:apply` で自動修正。
- **javac `-Xlint:all -Werror`**: コンパイラ警告はすべてエラー。ただし `processing` (アノテーション処理) と `serial` (シリアライズ) の警告は `-Xlint:-processing -Xlint:-serial` で外している。
- **Error Prone**: よくあるバグのパターンを検出。
- **NullAway** (JSpecify): `com.example.backend` 配下はすべて非 null が既定。null になりうる値には `org.jspecify.annotations.Nullable` を付ける。
- **テスト用の JVM**: Mockito のエージェントは `-javaagent` で起動時に読み込み、`-XX:-EnableDynamicAgentLoading` で実行中のエージェントの読み込みを禁止する (JDK が将来禁止する動作で、警告が出るため)。Mockito がブートクラスパスに追加することによる CDS の警告を避けるため `-Xshare:off`。Testcontainers が使う JNA にネイティブアクセスを許可するため `--enable-native-access=ALL-UNNAMED`。
- **DB スキーマのテスト** (`DatabaseSchemaTest`): マイグレーションを適用した DB を調べ、すべての外部キーにその列で始まる索引があること、名前が `_is_known` で終わる CHECK 制約の値が対応する Java の enum (履歴の種類は `ActivityChange` の実装) と一致すること、書くだけでどこからも読まれない列が無いことを検査する。設計の誤りとして、主キーも行全体の一意の索引も無い表、ほかの索引の先頭と同じ列だけの索引 (その索引で足りる)、避ける型 (`char`・`varchar(n)`・`money`・浮動小数点・`json`・`timetz`・`serial`。代わりに `text`・`numeric`・`jsonb`・`timestamptz`・`uuidv7()`)、null を許す boolean (名前の無い 3 つめの状態になる)、名前に password・secret・token を含むのに `_hash` で終わらない列 (秘密をそのまま持つ) も検出する。`_is_known` の制約を増やしたらテストの対応表に足す。
- **性質テスト** (jqwik、`*PropertyTest`): 例を 1 つずつ書く代わりに、どの入力でも成り立つ性質を書き、jqwik が作る入力 (既定で 1 つの性質につき 200 通り、`src/test/resources/junit-platform.properties`) で確かめる。対象は計算の込み入ったドメイン: 営業時間 (区間を分けて足しても合計が同じ、経過時間を超えない、夏時間の地域を含む)、SLA の経過時間 (時刻が進んでも減らない、動いている時計は 1 分ごとに 1 分進み、止まった時計は進まない)、当番表 (期間を隙間も重なりもなく覆い、各時刻の当番と一致する)。契約による利用可否 (`PortalAudiencesPropertyTest`) は、ランダムな契約 (会社と組織、期間、プランとオプション)、所属、主管部のタイムゾーン、時刻で作った DB に、SQL (`JdbcPortalAudiences`) の答えと、テストの中の小さな参照モデルの答えが一致するかを照合する (差分テスト。自分で Postgres のコンテナを起こし、100 通り)。CI で毎回同じ入力を試すように、`@Property` には `seed` を必ず書く (`TestRulesTest` が検査する)。失敗した入力は縮めて (shrinking) 報告される。
- **テストのテスト** (`TestRulesTest`、ArchUnit): テストのクラスが ArchUnit の `allowEmptyShould` (対象のクラスが 0 個でも通す) を使うこと、JUnit の `Assumptions`・`@Disabled`・`org.junit.jupiter.api.condition` (条件付きで飛ばす) を使うことを禁止する。パッケージの改名で対象が消えた規則や、飛ばされたテストが、何も確かめずに成功するのを防ぐ。
- **存在しない URL の検出** (`UnmappedRequests`): API テスト (`ApiTest`) の MockMvc が、どのコントローラにも届かずに 404 になった要求と、405 になった要求で失敗する。「見せてはいけないものは 404」を確かめるテストが、URL の書き誤りでも通ってしまうのを防ぐ。
- **SQL の数** (`StatementCountApiTest`): 一覧を返す主な API で、行の数を増やしても発行する SQL の文の数が変わらないことを、`StatementCounter` が DB への接続を包んで数えて確かめる。1 件ごとに SQL を出す (N+1) と落ちる。
- **DB の不変条件** (`DatabaseInvariants`): API テスト (`ApiTest`) の各テストの後に、表をまたぐ整合 (依頼・タスク・テンプレートのチームが依頼のサービスの主管部のチームであること、スタッフ用の項目の値・依頼の契約とプラン・契約のプランとオプションが同じサービスのものであること、承認待ちの承認が依頼の今のステータスにあり、まだ承認が足りず、承認者が足りること) を破った行を SQL で探し、そのテストの前に無かった行があれば失敗する。テストは操作をするだけで、どの操作の後でも成り立つべきことはここでまとめて確かめる。1 行で決まる条件は CHECK 制約、ほかの表の行を指す条件は外部キーで守り、ここには書かない。
- **API の仕様** (`RecordSchemas`、`RecordSchemasTest`): `dev` プロファイルが出す API の仕様 (`/api/openapi.json`) で、record の項目のうち `@Nullable` でないものを必須に、`@Nullable` のものを null になりうると書く。型の名前は完全修飾名にする (`springdoc.use-fqn`。単純名では別の機能の同じ名前の record、たとえば `Person` が 1 つに混ざり、仕様が実際の応答と違っていた)。API のファジングが応答をこの仕様で検査する。
- **知らない項目の拒否** (`spring.jackson.deserialization.fail-on-unknown-properties`): 要求の本文に API の知らない項目があれば 400 を返す。画面が項目の名前を書き誤ると、黙って無視されて保存されない不具合になるため。外部のツールが送るアラートと Webhook の受け口 (`AlertBody`、`SubmissionBody`) だけは、知らない項目を無視する。
- **要求の本文の要素** (`RequestBodyElementsTest`): コントローラの `@RequestBody` の型をたどり、リストや Map の要素に `@NotNull` が、入れ子の record に `@Valid` が無ければ失敗する。無いと `[null]` を送られたときにコントローラが NPE で 500 を返し、入れ子の項目の検査が動かない (API のファジングで見つけた)。
- **NUL 文字の拒否**: PostgreSQL の文字列は NUL 文字 (U+0000) を持てず、そのまま SQL に渡すと 500 になる。JSON の文字列は `TextWithoutNul` (Jackson のモジュール) が、クエリ文字列は `NulInQueryFilter` が 400 で拒む。壊れた multipart の本文と、読めないクエリの引数も `ApiExceptionHandler` が 400 にする。
- **テストの順序のランダム化**: JUnit はテストのクラスとメソッドを毎回ランダムな順で実行する (`src/test/resources/junit-platform.properties` の `MethodOrderer$Random` と `ClassOrderer$Random`)。前のテストが残したデータや状態に頼るテストを見つけるため。失敗した順序は、ログに出る乱数の種を `-Djunit.jupiter.execution.order.random.seed=<種>` に渡すと再現できる。
- **SQL の時刻** (`SqlClockTest`): `src/main/java` の SQL に `now()`、`current_timestamp`、`current_date` など DB の時計を読む関数があれば失敗する。SQL も `:now` に `OffsetDateTime.now(clock)` を渡し、テストが進めた時刻で動くようにする。列の既定値 (`DEFAULT now()`) は、行を足した時刻を残すだけなので対象外。
- **ミューテーションテスト** (PIT): `./mvnw test-compile pitest:mutationCoverage`。コードを少しずつ書き換えた版 (ミュータント) を作り、テストが失敗するかを確かめる。生き残ったミュータントが 1 つでもあれば失敗する (`maxSurviving` 0。`mutationThreshold` 100 だけでは割合が丸められ、ミュータントが 200 を超えると 1 つの生き残りを見逃すため併用する)。レポートは `target/pit-reports/index.html`。
  - 所要時間の大半は、クラスごとに起動するテスト用の JVM (minion) で Spring のコンテキストとコンテナを立ち上げる時間 (手元で 1 クラスあたり約 10 秒)。すべてを解析すると CI でおよそ 30 分かかるので、ジョブの制限時間は 60 分にしている。
  - CI では、重いので、ふだんの pull request と main への push では解析しない (ユーザーの指示、2026-12-03)。CI を手動で起動 (`workflow_dispatch`) したときはすべてのクラスを、ラベル `mutation-testing` を付けた pull request では変更内容から決めた範囲を解析する (`scripts/mutation-scope.mjs`、判断の結果はジョブの Summary に出る)。フェーズの完了時の点検で手動で起動する。ラベルを付けた pull request では、変わった本番コードのクラスと、テストが変わったクラス (`RequestDeskTest` なら `RequestDesk`) を含む機能 (`com.example.backend.<グループ>.<機能>` のパッケージ。`shared` は 1 つの機能とみなす) のクラスをすべて解析する。呼び出し側だけを変えて、変えていない同じ機能のクラスのミュータントが生き残るようになることがあるため (8-5 で、戻り値を使わなくなった `JdbcAutomationRules.delete` を PR の解析が見逃した)。どちらも無ければ (フロントエンドやドキュメント、`src/main/resources` だけの変更など) 解析しない。`pom.xml` や Maven Wrapper が変わったとき、テストを消したときはすべてを解析する。範囲を絞った解析で PIT が「ミュータントが無い」と警告しないよう、ミュータントを必ず持つ `shared.domain.Text` を常に対象に含める。範囲外のクラスで生き残るミュータント (共有のテスト部品の変更で検出が弱まったなど) は、フェーズの区切りのすべてのクラスの解析で見つかる。解析は機能ごとのジョブに分けて並列に動かす (すべてのときは機能の数だけ、pull request では変わった機能の数だけ)。1 つのジョブですべてを解析すると 60 分の制限を超え、main の解析が取り消され続けていたため (8-4 から 9-3 まで)。クラスが 60 (`MOST_CLASSES_IN_ONE_SHARD`) を超える機能 (いまは `servicedesk.request`) は、レイヤー (`servicedesk.request.domain` など) ごとのジョブに分ける。`request` の 161 クラスを 1 つのジョブで解析すると 30 分を超え、`request` に触れるすべての pull request の待ち時間を決めていたため。ジョブは最大 16 (`MOST_SHARDS`) にして、機能を実行時間の長い順に、いちばん空いているジョブに詰める。機能ごとに 1 つのジョブにしていたときは、すべての解析で 54 のジョブになり、無料のプランで同時に動かせる 20 を超えて最後のジョブが 33 分待ち、全体で 40 分かかっていたため (ジョブごとに、コンパイルとすべてのテストでの網羅の計測に約 3 分 (`SHARD_OVERHEAD_SECONDS`) かかるので、ジョブが少ないほど合計も減る)。実行時間は `scripts/mutation-durations.json` に機能ごとの秒で記録し、記録の無い機能はクラスの数から見積もる。記録が 600 秒 (`LONGEST_UNIT_SECONDS`) を超える機能は、レイヤーごとに分けてから詰める。すべての解析を手動で起動した後は、`node scripts/record-mutation-durations.mjs <run id>` で記録を更新してコミットする。解析のジョブは `backend` のジョブの後に動く。`backend` が Maven のキャッシュに PIT のプラグインまで入れて保存し、解析のジョブはそれを戻すだけにする。依存が変わってキャッシュが空のとき、10 を超える解析のジョブが同時に Maven Central から取りに行き、429 (Too Many Requests) で落ちていたため (7・9・11 の点検で記録)。
  - 手元で範囲を絞るには `-DtargetClasses=com.example.backend.foo.bar.Baz,'com.example.backend.foo.bar.Baz$*'` を付ける (既定の対象 `com.example.backend.*` は `pom.xml` のプロパティ `targetClasses`)。
  - 対象は `BackendApplication` と `*Configuration` 以外のすべてのクラス。Spring のコンテキストは JVM の中で 1 度しか起動しないため、起動時にだけ動く設定クラスは最初のテストでしか検証されず、正しく測れないので外している。解析の範囲を決める `scripts/mutation-scope.mjs` は、外すクラスを `pom.xml` の `excludedClasses` から読み、外したクラスだけのジョブを作らない。
  - 時間切れ (`TIMED_OUT`) のミュータントも CI では失敗になる (PIT が警告を出すため)。条件を反転すると終わらなくなるループ (`for (d = start; !d.isAfter(end); d = d.plusDays(1))` など) は、範囲のストリーム (`datesUntil` など) で書く。
  - 時間切れの判定には `timeoutConstant` 20 秒を足している。minion は最初のテストで Spring のコンテキストを起動するので、負荷の高い CI では既定の 4 秒では終わるテストまで時間切れになった (5-2 の CI で `RequestNotifier` のミュータントが時間切れになった。手元では 1 秒以内に倒れる)。
  - ミュータントが生き残ったら、まずテストの穴を埋める。書き換えても振る舞いが変わらない (等価な) ミュータントは、多くの場合そのコードが不要なことを示すので、コードを消すか単純にする。それでも残る場合は除外を足さずにユーザーに相談する。

## フロントエンドの構成

```
src/
├── main.ts              エントリポイント
├── app/                 アプリ全体: ルート部品、ルーター、メニュー、マニュアル、用語集、i18n、Query の設定
├── features/<group>/<name>/  グループ (バックエンドと同じ分け方) の中の機能ごと。画面、部品、API 呼び出し、文言、ルートをすべてこの中に置く
│   └── index.ts         他の機能と app に公開するもの (ルート、文言、フックなど)
└── shared/              UI 部品 (画面の枠の AppPage、空の表示の EmptyState、読み込み中・エラー表示の QueryState など)、API クライアント、CSV の読み取り (`csv`) と取り込みのパネル、共通の文言
```

`dependency-cruiser` (`.dependency-cruiser.mjs`) が以下を検査します。

- 循環 import、どこからも import されないファイル、解決できない import
- `package.json` にないパッケージ、アプリのコードからの devDependencies やテストコードの import
- `shared` から `features` / `app` への import、`features` から `app` への import
- 他の feature と `app` からは、feature の `index.ts` だけを import できる (中のファイルを直接 import しない)
- feature はグループの中 (`src/features/<group>/<feature>/`) に置く。`src/features/` やグループの直下にファイルを置かない

## フロントエンドのその他のチェック

- **Prettier**: フォーマット。`npm run format` で自動修正。
- **ESLint**: typescript-eslint の strict-type-checked と stylistic-type-checked、eslint-plugin-vue の recommended、eslint-plugin-vuejs-accessibility の recommended (ラベルの無い入力、キーボードで操作できない要素、`autofocus` など。ラベルは入れ子と `for` のどちらかでよい)。警告も 0 件でなければ失敗。テストのファイルには @vitest/eslint-plugin の recommended (アサーションの無いテスト、条件付きのアサーション、飛ばしたテストなどを検出) を、E2E には eslint-plugin-playwright のうちテストの正しさに関わる規則 (アサーションの無いテスト、`await` の付け忘れ、条件付きのアサーション、飛ばしたテスト、必ず通るアサーションなど) を、どれもエラーとして使う。`QueryClient.clear()` は禁止 (表示中の `useQuery` がキャッシュから切り離され、ログアウト後も前の利用者の情報を表示し続けるため。`removeQueries` を使う)。
- **テストの順序のランダム化**: Vitest はテストを毎回ランダムな順で実行する (`vitest.config.ts` の `sequence.shuffle`)。失敗した順序は、出力の乱数の種を `npx vitest run --sequence.seed=<種>` に渡すと再現できる。
- **ブラウザーに残すもの**: ESLint の `no-restricted-globals` が、`src/shared/ui/stored.ts` と `src/shared/ui/stored-draft.ts` の外での `localStorage`・`sessionStorage` の直接の利用を禁じる。共用の端末で次の利用者に残らないよう、利用者が打った文は `useStoredDraft` (`draft.` で始まるキー、ログインとログアウトで消える) で残すため。
- **vue-tsc**: 型チェック (`noUncheckedIndexedAccess` 有効)。
- **knip**: 使われていないファイル、export、依存パッケージ。
- **文言のテスト** (`src/app/__tests__/messages.spec.ts`): コードが参照する i18n キーがすべて定義されていること、定義したキーがすべて使われていること。`` t(`prefix.${x}`) `` のような動的なキーは、その接頭辞で始まるキーを使用中とみなす。
- **変更の失敗の表示のテスト** (`src/app/__tests__/mutation-failures.spec.ts`): 画面 (`.vue`) で使う変更の composable (`useMutation` を呼ぶもの、それを呼ぶもの) の戻り値ごとに、`.error`・`.isError` を参照するか、すべての `mutate` の呼び出しに `onError` を渡していなければ失敗する。保存や削除が失敗しても画面に何も出ず、成功したように見えるのを防ぐ。
- **画面の枠のテスト** (`src/app/__tests__/page-layout.spec.ts`): ログインして開く画面 (ルートの `meta.public` が無いもの) は、テンプレートのいちばん外を `AppPage` (`src/shared/ui/AppPage.vue`) にしなければ失敗する。`AppPage` が見出し・説明・右上の操作 (`actions`)・戻り先 (`back`) の位置と、本文の幅をそろえる。幅は `narrow` (1 つのフォームや読み物: 依頼の画面、アカウント、記事など)、`standard` (一覧や設定、既定)、`wide` (左右に分けた一覧と詳細や、列の多い表: キュー、資産、ユーザー、組織など) の 3 つ。空の一覧は `EmptyState` で出し、次にできる操作があればボタンを中に置く。ページの作る操作のボタンは「〜を追加」とし、`+` を付けない。
- **npm**: `.npmrc` の `engine-strict` で Node.js のバージョン違いを拒否。依存のインストールスクリプトは `package.json` の `allowScripts` で明示的に許可したものだけ。CI で `npm audit` (low 以上で失敗)。

## E2E

`frontend/e2e/` の Playwright のテストを、compose で起動したアプリ全体に対して実行します。`e2e/fixtures.ts` の `page` は、ブラウザのコンソールのエラーと警告、ページのエラー、4xx / 5xx の応答を集め、1 件でもあればテストを失敗させます。

## リポジトリ全体のチェック

- **コメントの禁止** (`scripts/check-no-comments.mjs`): Git で管理しているファイルと、まだ追加していない (無視されていない) ファイルのコメントを検出して失敗する。例外は、動作に必要なもの (`/// <reference>`、シェバン、Dockerfile の `# syntax=`) と、コードからは読み取れない外部の事情を書いた 1 行のコメントで `external:` で始まるもの。生成物や外部から取り込んだもの (`.claude/`、`mvnw`、`package-lock.json`) と、変更できない適用済みのマイグレーション (`V1__init.sql`) は対象外。知らない種類のファイルがあると失敗するので、ファイルの種類を増やしたらスクリプトに追加する。文字列と、JavaScript・TypeScript の正規表現リテラルの中の `//` はコメントとみなさない。読み取りの処理は `scripts/comments.mjs` にあり、`node --test scripts/comments.test.mjs` で検査する (CI の Repository rules で実行)。
- **適用済みのマイグレーションの保護** (`scripts/check-migrations.mjs`): main (main の上では 1 つ前のコミット) との差分で、適用済みの `V*.sql` の変更・削除と、新しいマイグレーションの名前の誤り・番号の重複・適用済みの最大より小さい番号を検出して失敗する。CI のテスト用 DB は毎回空から作るので、Flyway のチェックサム検査ではこれらを見つけられない。判定の処理は `scripts/migrations.mjs` にあり、`node --test scripts/migrations.test.mjs` で検査する (CI の Repository rules で実行)。
- **列挙の食い違いの検出** (`scripts/check-enum-sync.mjs`): フロントエンドの一覧 (`z.enum([...])` と `[...] as const`) のうち、バックエンドの enum の定数と半分以上が重なるものを、その enum を写したものとみなし、enum の定数が欠けていれば失敗する。バックエンドに値を足してフロントエンドに足し忘れると、zod の検査で画面が読み込めなくなるため。画面だけの値 (逆向きのリンクなど) を足すのはかまわない。判定の処理は `scripts/enum-sync.mjs` にあり、`node --test scripts/enum-sync.test.mjs` で検査する (CI の Repository rules で実行)。
- **アップロードの上限の検出** (`scripts/check-upload-limits.mjs`): コントローラのうち、本文に `MultipartFile`・`@RequestBody byte[]`・`InputStream` を受け取る `POST`・`PUT`・`PATCH` のパスを集め、`frontend/nginx.conf` でそのパスに当たる `location` (完全一致を先に、次に正規表現) に `client_max_body_size` がなければ失敗する。nginx の既定の上限は 1 MB で、手元の開発 (Vite) では通るのに Docker の構成だけで 413 になるため。判定の処理は `scripts/upload-limits.mjs` にあり、`node --test scripts/upload-limits.test.mjs` で検査する (CI の Repository rules で実行)。
- **監査ログの項目名の検出** (`scripts/check-audit-fields.mjs`): バックエンドの `new SettingChange("<項目>"` の項目名を集め、`frontend/src/features/analytics/audit-log/messages.ts` の `auditLog.fields` に表示名がなければ失敗する。表示名がないと監査ログの画面が vue-i18n の警告を出し、項目名がそのまま出るため。判定の処理は `scripts/audit-fields.mjs` にあり、`node --test scripts/audit-fields.test.mjs` で検査する (CI の Repository rules で実行)。
- **表の持ち主の検査** (`scripts/check-table-ownership.mjs`): `INSERT INTO` で行を足す機能をその表の持ち主とし、1 つの表に持ち主が複数あれば失敗する。ほかの機能の SQL がその表を使う (`FROM`・`JOIN`・`UPDATE`) なら、その機能は持ち主の機能を Java で import していなければならない。SQL で他の機能の表を直接読むと、ArchUnit の循環の検査から見えない依存ができるため。依頼の番号の採番 (`request` が `itService` の `services` の連番を進める) のように、依存の向きに沿った利用は許す。機能 (`<グループ>/<機能>/<レイヤー>/`) の外のファイルが表を使っても失敗する (持ち主を決められず、検査が素通りになるため)。判定の処理は `scripts/table-ownership.mjs` にあり、`scripts/table-ownership.test.mjs` で検査する (CI の Repository rules で実行)。
- **DB の設計書の検査** (`scripts/check-db-docs.mjs`): DB の設計書 (`docs/db/`) は表をドメインに分け、ドメインごとに 1 つのファイル (`docs/db/<ドメイン>.md`) に論理設計 (前半) と物理設計 (後半の `## 物理設計` の節) を置き、目次を `docs/db/README.md` に置く。ドメインはバックエンドの機能のグループと同じで、設計書がグループごとに 1 つずつあり、それ以外のファイルやフォルダがないことを確かめる。表は、その表に行を足す (`INSERT INTO`) 機能のグループのドメインに書く (持ち主は `scripts/table-ownership.mjs` と同じ方法で決める)。どのドメインにも無い表と、持ち主のグループと違うドメインに書いた表があれば失敗する。設計書がマイグレーションと合っているかも検査する。マイグレーションを使い捨ての PostgreSQL に適用したカタログ (`scripts/db-schema.mjs`、Docker が必要) と比べ、論理設計に実体のない表・属性のない列や、DB にない実体・属性があれば失敗する。物理設計の節、論理設計の主題領域ごとの ER 図 (mermaid、ほかのドメインの表に `[ドメイン]` を付ける)、目次の「ドメインの一覧」から後ろ (ドメインの間の参照の図と表の一覧) はカタログと論理設計の論理名から生成するので、内容が生成結果と違えば失敗する。`--write` を付けると生成する部分を書き直す。論理設計の文章 (実体と属性の説明) は手で書く。判定と生成の処理は `scripts/db-docs.mjs` にあり、`scripts/db-docs.test.mjs` で検査する (CI の Repository rules で実行)。
- **承認のモデル検査** (`scripts/approval-model.mjs`): 承認者の決裁とスタッフによる承認者の削除を、承認者 3 人・スタッフ 2 人・必要な承認 2 件の範囲で、あり得るすべての割り込み順に並べ、承認待ちのまま進めなくなる状態 (必要な数の承認が集まったのに待ち続ける、承認できる人が足りなくなる) が無いかを調べる。決裁と削除はどちらも、依頼の承認の行をロックしてから読み直す (`RequestApprovals.lock`)。`scripts/approval-model.test.mjs` が、ロックありのモデルに問題が無いことと、ロックなしのモデルでは 2 つの競合が見つかること (検査が効いていること) を確かめる (CI の Repository rules で実行)。もう 1 つのモデル (`exploreRoster`) は、承認者 2 人・ほかの人 2 人・必要な承認 2 件・承認者は 3 人まで、の範囲で、決裁 (承認・却下)、代理を頼む・解除する (`AbsenceDelegation`)、スタッフによる承認者の追加と削除 (`ApproverRoster`) をすべての順に並べる。どれも依頼の承認の行のロックの中で 1 回ずつ進むものとして扱う。同じ枠を 2 回数えないこと、承認待ちのまま承認者が必要な数より少なくならないこと、どの状態からも承認か却下にたどり着けること、承認された依頼の決裁が必要な数の別々の人から来たことを調べる。最後の 1 つは、1 人が 2 人分を承認できる誤り (承認者が自分の枠を承認し、ほかの承認者の代理としてもう 1 回承認する。DB の重点レビューの C) を見つけるためのもので、いまの手順 (1 人 1 票) では見つからないことをテストが確かめる。承認の手順を変えたら、モデルも合わせて直す。
- **CI の構成の検査** (`scripts/check-ci-workflow.mjs`): `.github/workflows/ci.yml` で、`CI passed` の `needs` にほかのすべてのジョブがあること (ないジョブは落ちてもマージを止めない)、`scripts/check-*.mjs` を CI が実行し、AGENTS.md と README.md がコミット前の確認 (`node scripts/verify.mjs`) を書いていること、Maven のキャッシュを使うジョブが `backend` の後に動くこと、`.github/workflows/` のすべての `uses:` がコミットの SHA で固定されていること (タグは後から別のコードに差し替えられる) を検査する。検査スクリプトのテストは `node --test scripts/*.test.mjs` で、足したものも自動で実行される。判定の処理は `scripts/ci-workflow.mjs` にあり、`scripts/ci-workflow.test.mjs` で検査する (CI の Repository rules で実行)。
- **ロードマップの検査** (`scripts/check-roadmap.mjs`): フェーズの表の状態と、「進行中・予定の作業」の小フェーズのチェックが食い違っていれば失敗する。ロードマップには予定・進行中・見送りだけを置くので、完了のフェーズに未チェックの「フェーズ N の完了時の全体の点検」が無いとき (点検を終えたのに消していない) と、小フェーズ以外のチェック済みの行が残っているときも失敗する (完了した記録で 3,700 行に膨らんでいたため、2026-12-11)。判定の処理は `scripts/roadmap.mjs`。
- **開発用データの順序の検査** (`scripts/check-dev-data-order.mjs`): 開発用データの `R__dev_*.sql` が、名前の順で後に流れるファイルが行を足す表を使っていれば失敗する。判定の処理は `scripts/dev-data-order.mjs`。
- **画面の幅の検査の対象** (`scripts/check-layout-pages.mjs`): ログインして引数なしで開ける画面が、すべて `frontend/e2e/layout.spec.ts` で開かれていなければ失敗する。この一覧の画面とログインの画面、依頼の詳細、ポータルの申請の画面は、幅の検査に加えて axe (@axe-core/playwright) で WCAG 2.2 AA の規則を検査し、違反が 1 件でもあれば失敗する (ライトの表示で、管理者として開く)。画面は `frontend/src/app/router.ts` と各機能の `routes.ts` から読む。判定の処理は `scripts/layout-pages.mjs` にあり、テストはすべての `routes.ts` を読めているかも確かめる (ディレクトリの構成を変えたときに検査が素通りにならないように)。
- **見えない文字の検査** (`scripts/check-invisible-characters.mjs`): BOM やゼロ幅の文字がソースにそのまま入っていれば失敗する。判定の処理は `scripts/invisible-characters.mjs`。
- **衝突の印の検査** (`scripts/check-conflict-markers.mjs`): main をマージして衝突を解いたときに、`<<<<<<<`・`|||||||`・`>>>>>>>` で始まる行が残っていれば失敗する (Markdown の見出しの下線と区別できない `=======` は見ない)。判定の処理は `scripts/conflict-markers.mjs` にあり、`scripts/conflict-markers.test.mjs` で検査する。
- **廃止した仕組みの語の検査** (`scripts/check-retired-words.mjs`): フェーズ 31 で外した、顧客企業ごとにサービスデスクを分ける仕組みの語と、「サービス」に統一する前の呼び名 (`scripts/retired-words.mjs`) が残っていれば失敗する。適用済みのマイグレーションとモデルの見直しの記録 (`docs/model-review.md`) は対象外。
- **製品名の検査** (`scripts/check-product-names.mjs`): ほかの製品やその会社の名前 (スクリプトに base64 で持つ) がリポジトリにあれば失敗する。lock ファイルは対象外。
- **マニュアルの更新の検査** (`scripts/check-manual.mjs`): main との差分で、画面やメニューを変えたり、ロードマップの小フェーズを完了にしたりしたのに、マニュアル (`frontend/src/app/manual-messages.ts`) を変えていなければ失敗する。ファイルの移動と import の書き換えだけの変更は、画面の変更とみなさない。判定の処理は `scripts/manual.mjs`。
- **マニュアルの画面の名前の検査** (`scripts/check-manual-labels.mjs`): マニュアルが「」で囲んだ名前が、どれかの画面の文言にあるかを検出する。`(会社名)` のような括弧は `{name}` のような差し込みにも合う。
- **モデルの見直しの記録の検査** (`scripts/check-model-review.mjs`): main との差分で、マイグレーションを足したか、`domain` の型を足した・消した・名前や形 (record の項目、enum の値、インスタンスの項目、継承の宣言) を変えたのに、モデル全体の見直しの記録 (`docs/model-review.md`) に新しい見出しが無ければ失敗する。新しい記録に 5 つの行 (変えたもの、重複した概念、不要な実体、複雑さ、用語) と、変えたマイグレーションの番号と型の名前がそろっていなければ失敗する。メソッドの中身だけの変更はモデルの変更とみなさない。判定の処理は `scripts/model-review.mjs`。見直しの手順は model-review スキル。
- **文書が指すコードの検査** (`scripts/check-doc-references.mjs`): README、AGENTS.md、docs/ (経緯を残す `roadmap.md`・`model-review.md`・`adr/` を除く) と、このリポジトリのスキル (`.claude/skills/README.md` の表にある取り込んだスキルを除く) で、`` ` `` で囲んだクラスの名前 (大文字で始まる複数の語の名前) がコードのどこにも無いとき、`backend/` などで始まるパスがリポジトリに無いとき (無視するファイルを除く) に失敗する。テストやクラスの名前を変えたり消したりしても文書が古い名前を指し続け、点検の手順が存在しないテストを頼りにしていたため (総点検 2026-12-10)。コードに無い外部の名前は `NAMES_FROM_OUTSIDE` に足す。判定の処理は `scripts/doc-references.mjs` にあり、`node --test scripts/doc-references.test.mjs` で検査する (CI の Repository rules で実行)。
- **構成の表の検査** (`scripts/check-architecture-doc.mjs`): この文書の「バックエンドのパッケージ構成」のグループの表に書いた機能が、バックエンドの `com.example.backend.<グループ>` とフロントエンドの `src/features/<グループ>` の実際のパッケージ・ディレクトリと一致しなければ失敗する。機能の追加・改名・統合のたびに表が古くなっていたため (2026-12-05 の点検で `itService` と `slametric`・`slagoal` が残っていた)。判定の処理は `scripts/architecture-doc.mjs`。
- **画面と API の型の突き合わせ** (`scripts/check-api-types.mjs`): 画面の API の型 (`frontend/src/shared/api/api-types.ts`) が、リポジトリに置いた API の仕様 (`docs/openapi.json`) から作ったものと一致しなければ失敗する。`--write` で作り直す。仕様がバックエンドの出すものと一致することはバックエンドの `ApiDescriptionTest` が確かめる。同じテストが、応答の型 (応答からたどれるすべての型) に、名前に password や hash を含む項目が無いことも確かめる (パスワードやハッシュを画面に返さないため。発行したときに一度だけ見せるトークンの `secret` は対象外)。画面は `getJson`・`sendJson` などに仕様のパス (`/api/requests/{key}` の形) と `{ path, query }` を渡し、本文はその操作の本文の型で、応答を読む zod のスキーマは応答の型と食い違いが無いこと (null になりうる項目を null として受け取る、仕様に無い項目を読まない、列挙の値が仕様より狭くない) を型チェックで確かめる (`src/shared/api/contract.ts`)。クエリの引数をまとめた record は `@ParameterObject` を付けないと仕様で 1 つの引数になるので、型を作るときに失敗する。判定の処理は `scripts/api-types.mjs`。
- **エージェント向けの指示の置き場所の検査** (`scripts/check-agent-instructions.mjs`): 開発のルールは、複数の AI のコーディングエージェントが読む共通のファイル名 `AGENTS.md` に置く。`AGENTS.md` があり 3 KB を超えないこと、`CLAUDE.md` が `AGENTS.md` を読み込む 1 行 (`@AGENTS.md`) だけであることを確かめる。チェックで守れる規則は、チェックの失敗の文に直し方を書き、AGENTS.md には書かない (文章の規則は守られたか確かめられず、毎回の文脈を食うため)。`CLAUDE.md` にルールを書くと、ほかのツールから見えなくなるため。判定の処理は `scripts/agent-instructions.mjs` にあり、`scripts/agent-instructions.test.mjs` で検査する (CI の Repository rules で実行)。
- **最初の読み込みの大きさ** (`scripts/check-bundle-size.mjs`、フロントエンドのビルドの後): ログインの画面などを最初に開くときに読む JavaScript (`index.html` の入口と `modulepreload` のチャンク) と CSS の、gzip した合計が予算 (`scripts/bundle-size.mjs` の `BUDGETS`、2026-12-08 の大きさの 1.15 倍ほど) を超えると失敗する。画面を足すときはルートか動的な `import` で遅れて読み、予算を上げるときは理由を `docs/decisions.md` に書く。
- **警告の禁止** (`scripts/fail-on-warnings.sh <コマンド>`): コマンドが成功しても、出力に警告やエラーがあれば失敗する。CI のビルド、テスト、E2E 後のサーバーログに使う。
- **すべてのチェックの実行** (`scripts/run-checks.mjs`): `scripts/check-*.mjs` をすべて並べて実行し、落ちたものの出力と、通った数だけを表示する。コミット前に 1 つずつ実行すると、通ったチェックの出力までエージェントの文脈に入り、新しいチェックの実行も忘れやすいため。表示の処理は `scripts/checks.mjs` にあり、`scripts/checks.test.mjs` で検査する。
- **要件と受け入れのテスト** (`scripts/check-requirements.mjs`): 要件は `spec/requirements/<グループ>.json` に、ID (`R<フェーズ>-<小フェーズ>-<番号>`)、1 文の振る舞い (120 文字まで)、受け入れのテスト (`<テストのクラス>#<メソッド>` か `frontend/<パス>.spec.ts > <テストの名前>`) で持つ。ID の重なり、テストの無い要件、存在しないテストを指す要件で失敗する。docs/roadmap.md のフェーズ 59 からの設計の節は「- 要件: …」の行で ID を挙げ、無い ID を挙げると失敗する。自然言語の設計書を仕様にすると、実装が仕様を満たすかを確かめられないため、振る舞いは先に書いた受け入れのテストで固定し、文章は 1 文の索引にとどめる (BDD)。判定の処理は `scripts/requirements.mjs` にあり、`scripts/requirements.test.mjs` で検査する (CI の Repository rules で実行)。
- **コミット前の確認** (`scripts/verify.mjs`): main から変えたファイル (まだコミットしていないものを含む) に関わるチェックだけを選んで流す。`backend/` ならバックエンドの `spotless:apply verify`、`frontend/` (または未ビルド) ならフロントエンドの `format` と `check`、`scripts/` なら `scripts/*.test.mjs`、そして常に `run-checks.mjs`。出力は `scripts/quiet.sh` で絞る。通ったら作業ツリーの tree のハッシュを `.git/verify-passed` に残す。Claude Code の `PreToolUse` のフック (`.claude/settings.json` から `scripts/verify-before-push.mjs`) が `git push` の前に、push する HEAD の tree が通ったものと違えばこれを流し、失敗したら push を止める。コミット前に流すチェックを AGENTS.md に並べると、エージェントが読み飛ばしたり古いコマンドを使ったりするため、1 つのコマンドと自動の実行に置き換えた。AGENTS.md と README.md がこのコマンドを書いていることは `scripts/check-ci-workflow.mjs` が確かめる。選び方は `scripts/verify-steps.mjs` にあり、`scripts/verify-steps.test.mjs` で検査する。
- **出力を絞った実行** (`scripts/quiet.sh <コマンド>`): コマンドの出力をすべてファイル (`$TMPDIR/quiet-logs/`) に書き、成功なら 1 行、失敗ならエラーや警告の行 (先頭の 80 行) と末尾の 40 行だけを表示する。バックエンドの `verify` は 2,500 行ほどを出し、そのまま読むとエージェントの文脈を大きく使うため (2026-12-11)。`scripts/quiet.test.mjs` で検査する。
- **CI の失敗の抜き出し** (`node scripts/ci-failures.mjs <PR の番号 | コミット | ブランチ>`): コミットのチェックのうち失敗したもの (失敗を集めるだけの `CI passed` は、ほかに失敗があれば除く) について、GitHub Actions のジョブのログから、落ちたステップの最初のエラーまでの 60 行と、すべてのエラーの詳細だけを表示する。E2E のログは 1 ジョブで 7 MB あり、ほとんどが通ったテストやダウンロードの進み具合のため。抜き出しの処理は `scripts/ci-logs.mjs` にあり、`scripts/ci-logs.test.mjs` で検査する。
- **検索から外す生成物** (`.ignore`): `docs/openapi.json`・`frontend/src/shared/api/api-types.ts`・`frontend/package-lock.json` は生成物で大きく (合わせて 800 KB ほど)、ripgrep を使う検索 (エージェントの Grep を含む) に引っかかると結果が膨らむため、`.ignore` に書いて外す。Git の管理やほかのチェックには影響しない。ファイルを直接指定した検索は外れない。

## CI

`.github/workflows/ci.yml` が pull request と main への push で動きます。ミューテーションテストを含めてすべてを解析するときは、手動で起動します (`workflow_dispatch`)。

pull request と main への push で、変わったファイルがすべて `backend/` と `frontend/` の外の Markdown (`docs/` の文書、README、AGENTS.md、スキルなど) のときは、Repository rules だけを動かし、Backend、Backend mutation testing、Frontend、End-to-end、CodeQL を省きます (`Choose whether the code jobs run` が `scripts/change-scope.mjs` で判断し、結果はジョブの Summary に出る)。文書を読む検査 (DB の設計書、モデルの見直しの記録、ロードマップ、マニュアル、エージェント向けの指示など) は Repository rules にあるので、文書だけの変更でも動きます。`docs/openapi.json` はバックエンドのテストが読むので、文書だけの変更に含めません。省いたジョブは「スキップ」になり、`CI passed` はスキップを失敗とみなさないので、必須チェックを変えずにマージできます。手動で起動したときは省きません。

| ジョブ | 内容 |
| --- | --- |
| Choose whether the code jobs run | 変わったファイルが文書だけかを判断し、文書だけなら下の Repository rules 以外のジョブを省く |
| Repository rules | `scripts/check-*.mjs` と、それらの検査スクリプトのテスト。Maven の依存に既知の脆弱性が無いこと (OSV-Scanner) |
| Backend | `./mvnw verify` (Spotless、Error Prone、NullAway、ArchUnit、Testcontainers を使うテスト) |
| Choose what to mutate / Backend mutation testing | `backend` の後に、`./mvnw test-compile pitest:mutationCoverage` を最大 16 のジョブで並列に実行する。機能 (大きい機能や時間のかかる機能はレイヤー) を、記録した実行時間で釣り合うようにジョブに詰める。手動で起動したときはすべての機能、ラベル `mutation-testing` を付けた pull request では変わったクラスを含む機能だけを解析し、それ以外 (ふだんの pull request と main への push) では解析しない。失敗したときは生き残ったミュータントの場所を注釈で表示 |
| Frontend | `npm ci`、`npm audit`、`npm run check` (format、lint、型チェック、import ルール、未使用コード、テスト、ビルド) |
| End-to-end | 3 つのジョブに分けて並列に動かす。どれもイメージをビルドして (依存の層は前の実行のものを Actions のキャッシュから使い、バックエンドの依存は `backend` ジョブの Maven のキャッシュから読む) compose で全体を起動する。2 つのジョブは Playwright の E2E を半分ずつ (`--shard`) 実行し、その後でバックエンドと nginx のログに警告やエラーがないことを確かめる。残りの 1 つは、ビルドしたイメージに既知の脆弱性が無いことを OSV-Scanner で、起動時のログに警告やエラーがないことを確かめてから、API のファジング (Schemathesis) で 500 が返らないことと、応答が API の仕様に合うことを確かめる (ファジングの不正な要求で出る警告はログの検査の対象にしない) |
| CodeQL | Java、TypeScript、GitHub Actions を CodeQL で解析し、リポジトリの Security のタブで開いたままの警告が 1 件でもあれば失敗 (`scripts/fail-on-codeql-alerts.mjs`)。pull request では変えた行の警告だけが対象。誤検知は理由を付けて Security のタブで却下する |
| CI passed | 上のジョブがすべて成功したときだけ成功。ブランチ保護の必須チェックにはこれを1つ指定する |

Backend、Backend mutation testing、Frontend のジョブは、コマンドを `scripts/fail-on-warnings.sh` 経由で実行し、出力に警告があれば失敗します。End-to-end は、ブラウザのコンソールの警告を `e2e/fixtures.ts` で、サーバーのログの警告を `scripts/fail-on-warnings.sh` で検出します。

依存パッケージ、GitHub Actions、Docker イメージの更新は Dependabot が毎週 PR を作ります。メジャーの更新は出しません (フェーズの完了時の点検で確かめます)。Dependabot の PR は、`CI passed` が通ると `.github/workflows/dependabot-auto-merge.yml` が自動でマージします。テストの Testcontainers は compose.yaml と同じイメージを使います (`ComposeImages` が compose.yaml から読みます)。

デモ用の VM へのデプロイは、CI とは別の `.github/workflows/deploy.yml` が行います (main へのアプリの変更のマージと手動の起動で動く。手順は docs/demo.md)。
