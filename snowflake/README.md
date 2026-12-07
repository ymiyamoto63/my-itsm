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
| `checks/run.sh` | 権限の検査。検査用の行を足して流し、最後に消す |

鍵の書き方は `PUBLIC`、`SERVICE:<サービス ID>`、`COMPANY:<顧客企業 ID>`、`ORG:<組織 ID>`、`STAFF:<サービス ID>`、`DEPT:<主管部 ID>`。だれがどの鍵を持つかはアプリが計算して `ITSM_SYNC` で同期する (36-4)。

## 権限の守り方

- 回答のロール `ASSISTANT_APP` が使えるのは、ウェアハウス、エージェント、検索ツールだけ。検索サービスと表には権限が無い。
- 検索ツールは、アプリが `agent:run` の `variables` で渡した変更できないセッション属性 `end_user_id` と、いま接続しているサービスユーザー (`CURRENT_USER()`) の両方に合い、今日が有効期間の中の鍵だけで検索する。属性が無い、鍵が無い、期限が切れた、別のサービスユーザーに結び付いた利用者は 0 件になる。
- 検索の後に、今の `DOCUMENTS` (公開中で、鍵が今も合うもの) ともう一度突き合わせる。索引の更新の遅れの間に公開範囲を狭めた文書も、ここで落ちる。
- 結果はツールの戻り値の上限 (32 KB) に収まるよう、5 件・抜粋 1,500 文字まで。
- 回答のサービスユーザーには、エージェントの実行中も読み取りだけに絞るセッションポリシー (`AGENT_RESTRICTED_SESSION_SCOPE`) を付ける。

これらの形 (権限の付け先、所有者の権限、ツールが 1 つだけであること、ポリシーの付け忘れ) は `node scripts/check-snowflake.mjs` が CI で検査する。動きはアカウントで `checks/run.sh` を流して確かめる。

## 権限の検査

`snow` に 2 つの接続 (`itsm_admin`: ASSISTANT_ADMIN、`itsm_app`: `ITSM_APP` のキーペア) を設定してから流す。接続の名前は `SNOWFLAKE_ADMIN_CONNECTION` と `SNOWFLAKE_APP_CONNECTION` で変えられる。検索の索引に検査用の行が入るまで最大 10 分待つ。

```bash
snowflake/checks/run.sh
```

確かめること: 属性が無い・知らない利用者・契約の終わった利用者・別のサービスユーザーに結び付いた利用者は 0 件、A 社のお客様は B 社だけの記事と下書きを引けない、狭めた記事は索引が追いつく前でも引けない、同じセッションで利用者を変えられない、アプリのロールで検索サービスと表を直接読めない・鍵を書き換えられない、質問文で絞り込みを外すよう頼んでも B 社の記事が出ない。

## アカウントで確かめること

公式の説明に書かれておらず、流してみないと分からないこと。どれかが成り立たなければ設計を見直す。

1. `variables` で渡したセッション属性を、所有者の権限で動く検索ツールの中で `SYS_CONTEXT` で読めるか。
2. 所有者の権限で動く手続きの中から `CORTEX_SEARCH_RETRIEVE` を呼べるか。中の `CURRENT_USER()` が接続しているサービスユーザーを返すか。
3. 行アクセスポリシーを付けた表を、検索サービスの元にできるか。
4. 手続きを使うカスタムツールの書き方 (`tool_resources` の `type: procedure`、`identifier`、`execution_environment`) が通るか。
5. `CORTEX_SEARCH_RETRIEVE` の結果が順位の順に並び、`SEQ4()` で順位を取れるか。絞り込みの属性の名前が大文字 (`AUDIENCE_KEYS`) で通るか。
6. データベースロール `SNOWFLAKE.CORTEX_AGENT_USER` があり、エージェントを使うのにそれで足りるか。
7. 埋め込みのモデル `snowflake-arctic-embed-l-v2.0` が東京リージョンで使えるか。
