---
name: verify-itsm
description: my-itsm のサービスデスク (Web の画面と API) を実際に起動し、お客様・エージェント・管理者としてブラウザで操作して、変更が動くことをスクリーンショットと API の応答で示す。画面や API の振る舞いを変えた後、E2E のテストより先に自分の目で確かめたいとき、または不具合を再現したいときに使う。
---

# アプリを動かして確かめる

E2E のテスト (`frontend/e2e/`) は CI が流す。このスキルは、変更した振る舞いを利用者と同じ経路で 1 回動かし、証拠を残すためのもの。どの機能をどう動かすかは、`.claude/skills/verify-itsm/scripts/journeys.mjs` の手順と、同じ操作の E2E (`frontend/e2e/`) を読む。

## 起動 (Launch)

```
.claude/skills/verify-itsm/scripts/launch.sh dev       # バックエンドを spring-boot:test-run、フロントエンドを vite で起動
.claude/skills/verify-itsm/scripts/launch.sh compose   # README の docker compose を -p my-itsm-verify で起動
```

- `dev`: JDK 25、Node 26 (`frontend/.node-version`)、Docker (Testcontainers が PostgreSQL と Mailpit を立てる) が要る。`frontend` で `npm ci` を済ませておく。画面は http://localhost:5173/ 。初回は Maven の依頼の取得で数分かかる。クラウドのサンドボックスはこちらを使う (中のコンテナから proxy を通れないので compose のビルドが落ちる)。
- `compose`: 手元の PC 向け。画面は http://localhost:8080/ 。
- どちらも空の DB からマイグレーションと開発用データ (`dev` プロファイル。アカウントは README の「開発用データ」、パスワードはすべて `password`) を入れて立ち上がる。`/readyz` が 200 で、画面が返り、管理者の API トークンが通るまで待ってから終わる。
- 状態は `/tmp/verify-itsm/instance.env` (モード、URL、起動したコミット) と `*.pid`・`*.log` に置く。
- ポートは 8080 と 5173 に決まっている (Vite の転送先が 8080 固定)。2 つ同時には動かせない。すでに誰かが使っていれば起動を拒む。ユーザーが自分で起動した開発用の環境は操作しない。

## 点検 (Doctor)

```
.claude/skills/verify-itsm/scripts/doctor.sh
```

読むだけ。自分が起動したプロセスかコンテナが動いていること、バックエンドの準備ができていること、画面が返ること、開発用データがあること (管理者の API トークン `mitsm_dev-admin-api-token` で `api/departments` が 200) を見る。起動後にコードが変わっていれば WARN を出す (`dev` でもバックエンドの変更は再起動まで反映されない。片付けてから起動し直す)。おかしいと思ったらまずこれを流す。

## 操作 (Drive)

```
PLAYWRIGHT_CHROMIUM_EXECUTABLE=<chromium のパス> .claude/skills/verify-itsm/scripts/drive.mjs <journey>
```

- `.claude/skills/verify-itsm/scripts/journeys.mjs` の名前付きの手順を、`frontend` の `@playwright/test` の Chromium で動かす。いまある手順: `portal-request-reply`。
- 手順は `({ page, expect, step, save, signIn, signOut, note })` を受け取る。`signIn('<アカウント>', '<パス>')` は README のアカウント (`customer`、`agent`、`admin` など) でログインしてそのパスを開く。`step('<見たこと>')` は全体のスクリーンショット、`save('<名前>.json', データ)` は API の応答を証拠に残す。
- 部品は役割と名前 (`getByRole`、`getByLabel`) で探す。名前は画面の言葉のまま (`frontend/src/**/messages.ts`)。同じ操作の E2E が `frontend/e2e/` にあれば、その書き方をまねる。
- `node scripts/verify.mjs` は、`dev` で起動したアプリがあり、そのあとバックエンドが変わっていなければ、変えた E2E をそのアプリで流す。何度も流すときは先に起動しておくと速い。
- 画面を探りながら 1 回だけ操作するなら、`frontend` で `npx playwright-cli` を使ってもよい (playwright-cli スキル)。
- 新しい振る舞いを確かめるときは、`journeys.mjs` に手順を足すか、その場の手順として同じ形で書く。
- `PLAYWRIGHT_CHROMIUM_EXECUTABLE` は、Playwright が自分で入れた Chromium を使うなら要らない。クラウドのサンドボックスでは `ls -d /opt/pw-browsers/chromium-*/chrome-linux*/chrome`。

## 注意

- 依頼の件名には時刻を入れて、前の試行の依頼と区別する。開発用データの依頼 (NET の例など) は変えない。
- 「未割り当ての依頼を見る」は `getByRole('button')` では見つからない。テキストで探す。
- `dev` では Mailpit のポートが毎回変わる (Testcontainers)。通知のメールを確かめるなら `compose` で http://localhost:8025 を見る。
- 見せてはいけないものの 404 も「400 以上の応答」として記録され、結果が `NOT PROVEN` になる。記録された 404 が狙った API だけであることを `log.txt` で確かめて、期待どおりと報告する。

## 証拠 (Evidence)

- `.verify-evidence/<journey>-<時刻>/` (Git では無視する) に、番号付きのスクリーンショット、`save` した JSON、`log.txt` (手順、ブラウザのエラーと警告、400 以上の応答、結果) が残る。
- `PASSED` は、手順が最後まで通り、かつブラウザのエラー・警告・400 以上の応答が 1 つも無いとき。どちらかがあれば `NOT PROVEN` で、終了コードは 1。
- 利用者の経路だけを使う。テスト用の API や DB の直接の書き換えで状態を作らない。操作と、その結果の状態の両方を写す。画面に出ない副作用 (保存された値、状態) は、別の人の画面か API (`save`) でも確かめる。
- 報告には、確かめた機能の ID、入口、証拠のフォルダを書く。

## 片付け (Cleanup)

```
.claude/skills/verify-itsm/scripts/cleanup.sh
```

自分が起動したプロセスグループ (`*.pid`) を止め、`compose` なら `-p my-itsm-verify` のコンテナをボリュームごと消し、`/tmp/verify-itsm` を消す。`.verify-evidence/` は残す。プロセス名で止めない。失敗した試行の後も毎回流す。
