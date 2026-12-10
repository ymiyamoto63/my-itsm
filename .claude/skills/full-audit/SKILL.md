---
name: full-audit
description: リポジトリ全体の総点検 (アーキテクチャ、コード、ユニット・結合・E2E のテスト、ドキュメント、表記の揺れ)。ユーザーが総点検や全体の見直しを頼んだときに使う。フェーズの区切りの点検は phase-review スキル。
---

# 総点検

フェーズの区切りの点検 (phase-review スキル) は、そのフェーズで変えた所を中心に見る。総点検は、フェーズに関係なくリポジトリ全体を見直し、不要なもの、非効率な処理、過度な抽象化、過不足、表記の揺れ、文書とコードの乖離を探す。

見つけた問題は、直すのと同じ PR で、同じ種類の誤りを機械的に見つけるチェック (lint・ArchUnit・テスト・`scripts/check-*.mjs`) を足し、そのチェックが元の誤りで落ちることを確かめる。機械で見つけられないものだけを phase-review スキルの点検項目に足す (AGENTS.md「エラーと発見の再発防止」)。

## 1. 基準をそろえる

- AGENTS.md「コミット前に必ず通すこと」のすべてを手元で通す (バックエンドの verify、フロントエンドの check、リポジトリ全体の検査)。
- 全クラスのミューテーションテストを main で手動で起動する (`gh api -X POST repos/<owner>/<repo>/actions/workflows/ci.yml/dispatches -f ref=main`)。時間がかかるので最初に起動し、ほかの点検と並べて進める。生き残りと時間切れは直す。成功したら `node scripts/record-mutation-durations.mjs <run id>` で記録を更新する。
- main の CI と Deploy の直近の結果、開いたままの PR (Dependabot を含む)、依存の新しい版 (`npm outdated`、`./mvnw versions:display-dependency-updates`) を確かめる。外部の一時的な失敗 (Maven Central の 429 など) と、docs/roadmap.md に理由を書いた見送りは除く。

## 2. phase-review の項目を全体に当てる

phase-review スキルの項目を、直前のフェーズだけでなく全体に当てる。

## 3. 全体を見る観点

### アーキテクチャ

- docs/architecture.md のグループと機能の表、依存の向き、ArchUnit と dependency-cruiser の規則が、いまのコードの形に合っているか。規則が古いパッケージ名を指して空振りしていないか (`allowEmptyShould` は `TestRulesTest` が禁止している)。
- 画面の API を通らない入口 (メール、Webhook、スケジュール、AI アシスタント、MCP) が、画面と同じ権限の確認を通るか。AI と MCP のツールは `ArchitectureTest` の `aiToolsReadOtherFeaturesAsTheAsker` が、ほかの機能のポートや `@Component` を直接使うことを検出する。ほかの入口に同じ形の規則が要らないか。
- 機能の大きさ (1 機能 100 クラスまで) に近い機能、グループをまたぐ依存が増えている所。

### コード

- 使われていないコード: フロントエンドは knip が検出する。バックエンドは、本番のコードで宣言にしか現れない名前 (テストからしか呼ばれないメソッドやクラス) を探す。たとえば `src/main/java` の単語を数え、宣言の 1 回しか出ない名前を挙げる。
- 一覧の読み方: `LIMIT` を付けて読んだ後に Java で除いていないか、上限を付けずに全件を読んでから Java で除いて切っていないか。`git grep -n '\.limit(\|closed.contains\|hidden.contains\|findAll().stream()' -- backend/src/main` で当たりを付け、見せない範囲と上限を SQL に入れる。
- 過度な抽象化: 実装が 1 つの domain・web のインターフェース (sealed の型は除く)、1 か所からしか使わない共通の部品、使われない設定や引数。application のポート (infrastructure が実装するインターフェース) は構成の決まりなので対象外。
- コメント (`check-no-comments.mjs`)、警告 (`fail-on-warnings.sh`) は CI が検出するので、ここでは見ない。

### テスト

- 実行されないテスト: バックエンドのテストのクラスの名前が `*Test`・`*Tests`・`Test*` で終わらない/始まらないと Surefire が拾わない。`@Test` を持つのにその名前でないクラスが無いか。
- 失敗を期待するテスト (400・403・404) が意図した理由で失敗しているか (phase-review の項目)。
- 名前が同じで中身も同じテスト、別の層で同じことを確かめているだけのテスト。E2E は画面の流れ、API テストは権限と境界、ドメインのテストは計算と規則、の分担から外れていないか。
- 画面とメニューの項目に、それを開く E2E があるか。

### ドキュメント

- 文書が指すクラスやファイルが実在するか: `scripts/check-doc-references.mjs` が、README・AGENTS.md・docs/ (経緯の `roadmap.md`・`model-review.md`・`adr/` を除く)・このリポジトリのスキルを検査する。文章の中身 (動きの説明) は機械で確かめられないので読む。
- README の開発用データ (アカウント、トークン、サービスのキー、URL) が `backend/src/main/resources/db/dev/` と合っているか。メールアドレスやキーを grep で突き合わせる。
- 置き換えた ADR に「置き換えた」と書いてあるか。docs/ の手順書 (demo.md、production.md、copilot-studio.md) が今の設定の名前と合っているか。
- マニュアルと用語集が実際の画面と合っているか (phase-review の項目)。

### 表記の揺れ

- 画面の文言 (`frontend/src/**/messages.ts`、`manual-messages.ts`、`glossary-messages.ts`) で、同じものを指す別の言葉の数を数える。たとえば ログアウトとその別の呼び名、削除/消す、キャンセル/取り消す、ユーザー/利用者、お客様/顧客、担当者/エージェント、ステータス/状態、追加/作成/登録。ボタンや見出しの名前は 1 つにそろえ、説明の文章では文脈に合う言葉でよい (顧客企業、利用者など意図して分けた言葉は docs/model-review.md と用語集を確かめる)。
- そろえた言葉は `scripts/retired-words.mjs` に足し、古い言葉が戻ったら CI が落ちるようにする。説明の文章まで巻き込まないよう、ボタンの名前などに絞った形にする (例: 引用符で囲んだ短い文字列の「〜を消す」)。

## 4. 記録する

- docs/roadmap.md に「総点検 (日付)」の節を足し、見つけたこと、直したこと、足したチェックと、足さなかった理由を書く。
- 文書とコードの食い違いは、どのファイルのどの記述がどう違ったかをユーザーに報告する (AGENTS.md「ドキュメントと実装の乖離」)。
- 1 つの PR にまとめ、CI が通ったらマージする (AGENTS.md「PR の進め方」)。
