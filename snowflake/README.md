# Snowflake 側の AI アシスタント

AI アシスタント (フェーズ 36) が使う Snowflake の定義と、権限の検査。設計の理由は [ADR 0001](../docs/adr/0001-ai-assistant-authorization-in-snowflake.md) と `docs/roadmap.md` の「フェーズ 36-3 の設計」。

まだ実際の Snowflake のアカウントで流していない (2026-12-07、ユーザーの判断)。最初にアカウントで流すときは、下の「アカウントで確かめること」を順に確かめ、結果をロードマップに記録する。

## 作り方

Snowflake CLI (`snow`) で、`setup/` を番号の順に流す。`01` と `07` の後半は ACCOUNTADMIN、それ以外は ASSISTANT_ADMIN で動く。空のアカウントに一度だけ流す前提で、作り直すときはデータベース `ITSM_ASSISTANT` を消してからにする。

```bash
for file in snowflake/setup/*.sql; do snow sql --connection itsm_owner --filename "$file"; done
```

流した後に手で行うこと:

- サービスユーザー `ITSM_APP` (回答) と `ITSM_SYNC` (同期) に公開鍵を設定する: `ALTER USER ITSM_APP SET RSA_PUBLIC_KEY = '<公開鍵>';`。秘密鍵はアプリのサーバーの環境変数にだけ置く。
- プロンプトインジェクションのガードレールを BLOCK で有効にする (Snowsight の AI の設定。SQL の書き方が公式の説明に無いため)。
- リージョンをまたぐ推論を有効にしない (`CORTEX_ENABLED_CROSS_REGION` は `DISABLED` のまま)。

## 置くもの

| ファイル | 内容 |
| --- | --- |
| `setup/01_account.sql` | ロール (`ASSISTANT_ADMIN` 持ち主、`ASSISTANT_SYNC` 同期、`ASSISTANT_APP` 回答)、ウェアハウス、データベース、サービスユーザー |
| `setup/02_tables.sql` | 文書 `KNOWLEDGE.DOCUMENTS`、検索の単位 `KNOWLEDGE.DOCUMENT_CHUNKS`、見てよい鍵 `SECURITY.ENTITLEMENTS` |
| `setup/03_row_access_policies.sql` | 文書と検索の単位の行アクセスポリシー。利用者の鍵と文書の鍵が合わなければ見せない |
| `setup/04_search_service.sql` | 検索サービス `KNOWLEDGE.KNOWLEDGE_SEARCH`。鍵の配列を絞り込みの属性にする |
| `setup/05_search_procedure.sql` | 認可付きの検索ツール `AGENT.SEARCH_KNOWLEDGE`。所有者の権限で動く |
| `setup/06_agent.sql` | エージェント `AGENT.ASSISTANT` (Secure agent)。使えるツールは検索ツールだけ |
| `setup/07_access.sql` | ロールへの権限と、回答のサービスユーザーのセッションポリシー |
| `setup/08_source_files.sql` | 主管部だけのファイルの置き場 (ステージ `KNOWLEDGE.SOURCE_FILES`)、情報源の登録 `SECURITY.SOURCES`、取り込み (手続き `KNOWLEDGE.LOAD_SOURCE_FILES` と 1 時間ごとのタスク)、ファイルを開く手続き `AGENT.OPEN_DOCUMENT` |
| `checks/run.sh` | 権限の検査。検査用の行を足して流し、最後に消す |

鍵の書き方:

| 鍵 | 文書 (記事の公開範囲) | 持つ人 |
| --- | --- | --- |
| `PUBLIC` | 一般公開 | すべての利用者 |
| `CUSTOMERS` | 契約の要らないサービスの、契約者限定の記事 | すべてのお客様 |
| `SERVICE:<サービス ID>` | サービスを契約している顧客 (契約の要らないサービスでは `CUSTOMERS` を付ける) | そのサービスを契約しているお客様 (有効期限は契約の終了日) |
| `SERVICE:<サービス ID>/COMPANY:<顧客企業 ID>`、`SERVICE:<サービス ID>/ORG:<組織 ID>` | 指定した顧客 | その企業か組織に属し、その企業か組織がサービスを契約しているお客様 |
| `DEPT:<主管部 ID>` | 主管部のサービスのすべての記事 (スタッフだけの記事を含む) と、主管部だけの情報源: 主管部のサービスの解決済みの依頼 (社内メモを含む) と、主管部のフォルダに置いたファイル | 主管部の所属者 (派遣・外部委託を含む)。管理者はすべての主管部 |

下書きも同期するが、検索ツールが公開中の文書だけを返す。だれがどの鍵を持つかはアプリ (`integration/assistant` の `AssistantSources`) が、ポータル・ヘルプセンター・依頼の画面で見せる判定と同じ規則で計算し、`ITSM_SYNC` で同期する。担当者は、扱うサービス (所属する主管部のサービス) の記事と依頼だけを読める。ほかのサービスは一般公開の記事だけ。

## 主管部だけのファイル

主管部の手順書などを AI アシスタントに読ませるには、ステージにフォルダを作ってファイルを置き、フォルダを主管部に結び付ける。主管部 ID は、管理者でアプリの API `GET /api/departments` を開くと、各主管部の `id` にある。

```sql
INSERT INTO ITSM_ASSISTANT.SECURITY.SOURCES (FOLDER, DEPARTMENT_ID, NAME)
VALUES ('network', '<主管部 ID>', 'ネットワーク部の手順書');
PUT file:///path/to/手順書.pdf @ITSM_ASSISTANT.KNOWLEDGE.SOURCE_FILES/network/ AUTO_COMPRESS = FALSE;
CALL ITSM_ASSISTANT.KNOWLEDGE.LOAD_SOURCE_FILES();
```

- 読むのは PDF、Word (`.docx`)、PowerPoint (`.pptx`)。`AI_PARSE_DOCUMENT` で文字にし、1,000 文字ずつに分けて検索の索引に入れる。
- タスクが 1 時間ごとに、増えた・変わった・消えたファイルと、結び付けを変えたフォルダを取り込み直す。すぐに反映するときは手続きを呼ぶ。
- 文書の ID は `FILE:<パスの SHA-256>`、リンクは `/api/assistant/files/<パスの SHA-256>`。アプリはこのリンクを、`ITSM_APP` で `end_user_id` を名乗ってから `AGENT.OPEN_DOCUMENT` を呼び、返った 5 分だけ有効な署名付き URL へ転送する。鍵の合わない利用者には何も返らず、アプリは 404 にする。
- アプリの同期は `FILE:` の文書に触らない (送った文書の ID だけを消す)。

## アプリからの同期

アプリは 5 分ごと (`app.assistant.sync-schedule`) に、今の記事と主管部のサービスの解決済みの依頼と見てよい鍵を、前回送った内容の控え (表 `assistant_synced_documents`・`assistant_synced_entitlements`) と比べ、違う所だけを SQL API (`/api/v2/statements`、キーペアの JWT) で送る。権限を狭める変更 (鍵の取り消し、文書の削除と更新) を先に、広げる変更 (鍵の付与) を後に送る。送れなかったときは控えを変えず、次の回に送り直す。

アプリの設定 (環境変数でも渡せる):

| 設定 | 既定 | 内容 |
| --- | --- | --- |
| `app.assistant.snowflake.account` | (空) | アカウントの識別子 (`<組織>-<アカウント>`)。空なら同期しない |
| `app.assistant.snowflake.private-key` | (空) | `ITSM_SYNC` の秘密鍵 (暗号化していない PKCS#8 の PEM) |
| `app.assistant.snowflake.user`・`role`・`warehouse`・`database` | `ITSM_SYNC`・`ASSISTANT_SYNC`・`ASSISTANT_WH`・`ITSM_ASSISTANT` | 同期の接続 |
| `app.assistant.snowflake.app-user` | `ITSM_APP` | 鍵を名乗ってよいサービスユーザー (`ENTITLEMENTS.APP_USER`)。回答の接続にも使う |
| `app.assistant.snowflake.app-private-key` | (空) | `ITSM_APP` の秘密鍵 (暗号化していない PKCS#8 の PEM) |
| `app.assistant.snowflake.app-role`・`agent` | `ASSISTANT_APP`・`AGENT.ASSISTANT` | 回答の接続のロールと、実行するエージェント (`<スキーマ>.<名前>`) |
| `app.assistant.snowflake.url` | (空) | 接続先を変えるとき。空なら `https://<account>.snowflakecomputing.com` |

## アプリからの回答

AI アシスタントへの質問は、サーバーが Cortex Agent の実行 API (`/api/v2/databases/<database>/schemas/<スキーマ>/agents/<名前>:run`) を `ITSM_APP` のキーペアの JWT とロール `ASSISTANT_APP` で呼ぶ。質問した利用者の ID は、変えられないセッション属性 `end_user_id` として `variables` で渡す。会話の履歴はブラウザが持ち、毎回付けて送る。答えはストリーミング (`text/event-stream`) で受け取り、そのまま画面に流す。答えの中の `[n]` を検索ツールの結果と突き合わせ、結果にあった記事だけを引用として出す。`app.assistant.snowflake.account` が空のときは、Snowflake を呼ばずに「接続されていない」と答える。

## 権限の守り方

- 回答のロール `ASSISTANT_APP` が使えるのは、ウェアハウス、エージェント、検索ツール、ファイルを開く手続きだけ。検索サービス、表、ステージには権限が無い。
- ファイルを開く手続きは検索ツールと同じく、セッション属性と `CURRENT_USER()` に合う鍵を持つ利用者にだけ署名付き URL を返す。ステージは内部ステージで、署名付き URL で開けるようサーバー側の暗号化 (`SNOWFLAKE_SSE`) にする。
- 検索ツールは、アプリが `agent:run` の `variables` で渡した変更できないセッション属性 `end_user_id` と、いま接続しているサービスユーザー (`CURRENT_USER()`) の両方に合い、今日が有効期間の中の鍵だけで検索する。属性が無い、鍵が無い、期限が切れた、別のサービスユーザーに結び付いた利用者は 0 件になる。
- 検索の後に、今の `DOCUMENTS` (公開中で、鍵が今も合うもの) ともう一度突き合わせる。索引の更新の遅れの間に公開範囲を狭めた文書も、ここで落ちる。
- 結果はツールの戻り値の上限 (32 KB) に収まるよう、5 件・抜粋 1,500 文字まで。
- 回答のサービスユーザーには、エージェントの実行中も読み取りだけに絞るセッションポリシー (`AGENT_RESTRICTED_SESSION_SCOPE`) を付ける。

これらの形 (権限の付け先、所有者の権限、ツールが 1 つだけであること、ポリシーの付け忘れ、ステージの暗号化) は `node scripts/check-snowflake.mjs` が CI で検査する。動きはアカウントで `checks/run.sh` を流して確かめる。

## 権限の検査

`snow` に 2 つの接続 (`itsm_admin`: ASSISTANT_ADMIN、`itsm_app`: `ITSM_APP` のキーペア) を設定してから流す。接続の名前は `SNOWFLAKE_ADMIN_CONNECTION` と `SNOWFLAKE_APP_CONNECTION` で変えられる。検索の索引に検査用の行が入るまで最大 10 分待つ。

```bash
snowflake/checks/run.sh
```

確かめること: 主管部の鍵を持つ利用者だけが主管部のファイルを引けて開ける、属性が無い・知らない利用者・契約の終わった利用者・別のサービスユーザーに結び付いた利用者は 0 件、A 社のお客様は B 社だけの記事と下書きを引けない、狭めた記事は索引が追いつく前でも引けない、同じセッションで利用者を変えられない、アプリのロールで検索サービスと表を直接読めない・鍵を書き換えられない、質問文で絞り込みを外すよう頼んでも B 社の記事が出ない。

## アカウントで確かめること

公式の説明に書かれておらず、流してみないと分からないこと。どれかが成り立たなければ設計を見直す。

1. `variables` で渡したセッション属性を、所有者の権限で動く検索ツールの中で `SYS_CONTEXT` で読めるか。
2. 所有者の権限で動く手続きの中から `CORTEX_SEARCH_RETRIEVE` を呼べるか。中の `CURRENT_USER()` が接続しているサービスユーザーを返すか。
3. 行アクセスポリシーを付けた表を、検索サービスの元にできるか。
4. 手続きを使うカスタムツールの書き方 (`tool_resources` の `type: procedure`、`identifier`、`execution_environment`) が通るか。
5. `CORTEX_SEARCH_RETRIEVE` の結果が順位の順に並び、`SEQ4()` で順位を取れるか。絞り込みの属性の名前が大文字 (`AUDIENCE_KEYS`) で通るか。
6. データベースロール `SNOWFLAKE.CORTEX_AGENT_USER` があり、エージェントを使うのにそれで足りるか。
7. 埋め込みのモデル `snowflake-arctic-embed-l-v2.0` が東京リージョンで使えるか。
8. SQL API の 1 回の要求 (`MULTI_STATEMENT_COUNT` = 2) で `SET_SYS_CONTEXT` を呼んだ後の `CALL AGENT.OPEN_DOCUMENT` が、その属性を読めるか。セッションポリシー `AGENT_RESTRICTED_SESSION_SCOPE` を付けた `ITSM_APP` で SQL API を使えるか。
9. ビューの中で `DIRECTORY(@ステージ)` を読めるか。所有者の権限の手続きとタスクの中で `ALTER STAGE ... REFRESH`、`AI_PARSE_DOCUMENT`、`GET_PRESIGNED_URL` を呼べるか。`AI_PARSE_DOCUMENT` が東京リージョンで使えるか。
