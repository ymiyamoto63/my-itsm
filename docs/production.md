# 本番の運用

本番では `prod` プロファイルで起動します (`SPRING_PROFILES_ACTIVE=prod`)。`dev` プロファイルの開発用データ (パスワードが `password` のアカウントなど) と API の仕様 (`/api/openapi.json`) は読み込みません。デモの環境 (`docs/demo.md`) は `dev` プロファイルのままです。

## 環境変数

既定値の無いものは、設定しないと起動に失敗します。

| 環境変数 | 内容 | 既定値 |
| --- | --- | --- |
| `APP_BASE_URL` | 利用者が開く URL (`https://` で始める)。メールのリンクと OAuth の発行者に使う | なし |
| `APP_INBOUND_MAIL_TOKEN` | メールの中継サービスが `POST /api/inbound-mail` に付けるトークン。32 文字以上の乱数にする | なし |
| `APP_INBOUND_MAIL_AUTHSERV_ID` | メールの中継サービスが付ける `Authentication-Results` の識別子 (authserv-id)。下の「メールの受付」 | 空 (担当者のメールはすべて社内メモにする) |
| `APP_MAIL_FROM` | 送るメールの差出人 (`名前 <アドレス>`) | なし |
| `MAIL_HOST` | 送信に使う SMTP サーバー | なし |
| `MAIL_PORT` | SMTP のポート | `587` |
| `MAIL_USERNAME`・`MAIL_PASSWORD` | SMTP の認証 | 空 |
| `MAIL_SMTP_AUTH` | SMTP の認証をするか | `true` |
| `MAIL_STARTTLS_REQUIRED` | STARTTLS で暗号化できないときに送らないか | `true` |
| `SESSION_TIMEOUT` | 操作の無いログインの有効期間 | `8h` |
| `MANAGEMENT_PORT` | メトリクスを出すポート。外に公開しない | `8081` |
| `SPRING_DATASOURCE_URL`・`SPRING_DATASOURCE_USERNAME`・`SPRING_DATASOURCE_PASSWORD` | アプリが使う DB の接続 (権限を絞った利用者) | なし |
| `SPRING_FLYWAY_USER`・`SPRING_FLYWAY_PASSWORD` | マイグレーションに使う DB の所有者 | なし |
| `APP_ASSISTANT_CLAUDE_*` | AI アシスタントの接続先・キー・モデル (README の「開発用データ」の AI アシスタントの段落) | 空 (使わない) |
| `APP_AUTOMATION_WEBHOOKS_INTERNAL_ADDRESSES_ALLOWED` | 自動化の Webhook とチャットの通知を、内部のアドレス (ループバック、プライベート、リンクローカル、共有のアドレス空間、マルチキャスト) に送ってよいか。社内のネットワークの受け口に送るときだけ `true` にする | `false` |
| `APP_AUTOMATION_WEBHOOKS_PLAIN_HTTP_ALLOWED` | 自動化の Webhook とチャットの通知に、暗号化しない `http://` の URL を保存・送信してよいか。`false` では `https://` だけを受け付ける | `false` |

秘密の値 (トークン、パスワード、API キー) はリポジトリに書かず、ホスティング先の秘密情報の仕組みで渡します。

## インスタンスの数

アプリ (`backend`) は 1 つだけ動かします。時刻で動く処理 (自動化のルール、アラートのエスカレーション) は、ほかのインスタンスと取り合う仕組みを持たないので、2 つ以上動かすと同じルールが同じ依頼に 2 回動きます。メールの送り直しは行のロック (`FOR UPDATE SKIP LOCKED`) で取り合うので重なりません。

## HTTPS

TLS はアプリの前に置くロードバランサーかリバースプロキシで終端し、`X-Forwarded-Proto: https` を付けて `web` (nginx) に転送します。

- HTTPS で届いた要求には `Strict-Transport-Security` を返します (API は Spring Security、画面は nginx)。HTTP で届いた要求には返しません。
- `prod` ではログインのクッキーに `Secure` を付け、HTTPS でだけ送らせます。

- `X-Forwarded-For` と `X-Forwarded-Proto` は、前段 (nginx) から届いたものを信じます。Spring は既定でプライベートのアドレスを前段とみなすので、利用者がプライベートのアドレスから直接つなぐ構成 (社内に置くなど) では、`server.tomcat.remoteip.internal-proxies` (環境変数 `SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES`) を nginx のアドレスだけに絞ってください。絞らないと、利用者が `X-Forwarded-For` を偽って、IP アドレスごとの試行の上限を逃れられます。

## メールの送信

アプリは送るメールを、送るきっかけになった操作 (返信や承認の依頼など) と同じトランザクションで DB (`outgoing_mails`) に記録し、操作がコミットされてから、操作の要求とは別のスレッド (2 本) で 1 度送ります。SMTP サーバーの応答が遅くても、操作の応答は待たされません。送る順番を待つメールが 1000 通を超えたときや、送る前にアプリが止まったときは、記録に残ったメールを 5 分後からの送り直しで送ります。操作が取り消されたらメールも記録されません。送れたら記録を消します。SMTP サーバーが受け取った後、記録を消す前にアプリが止まると、同じメールがもう一度届くことがあります。SMTP サーバーが止まっているなどで送れなかったメールは記録に残り、毎分の 15 秒に送り直します。待ち時間は 1 分から失敗のたびに倍にし (最長 1 時間)、10 回 (最初の失敗からおよそ 4 時間) 失敗したら諦めます。

送り直しは `MAIL_RETRY_SCHEDULED`、諦めたときは `MAIL_GIVEN_UP` をアプリのログ (`INFO`、ロガーは `QueuedOutbox`) に出し、どちらもメールの ID と失敗の理由を書きます (宛先は書きません。表には理由を残さないので、理由はログで調べます)。`MAIL_GIVEN_UP` を監視の対象にしてください。諦めたメールは `given_up_at` が空でない行として 30 日残り、その後の送り直しの処理で消します (本文に依頼の内容が入るため)。原因を直した後に送り直すときは、その行の `given_up_at` を空に、`next_attempt_at` を今にします。

## メールの受付

アプリは、メールの差出人 (`From`) で送った人を決めます。差出人を偽ったメールを防ぐため、中継サービスには次を求めます。

- SPF・DKIM・DMARC で差出人を確かめ、DMARC に不合格のメールを捨てる (`p=reject` に従う)
- 確かめた結果を `Authentication-Results` ヘッダー (RFC 8601) としてメールのいちばん上に付けて転送する

`APP_INBOUND_MAIL_AUTHSERV_ID` に中継サービスの識別子 (`Authentication-Results: <識別子>; ...` の `<識別子>`) を設定すると、アプリはいちばん上の `Authentication-Results` がその識別子で `dmarc=pass` のときだけ、担当者からのメールをお客様に見える返信にします。それ以外 (ヘッダーが無い、識別子が違う、不合格) の担当者のメールは社内メモとして残し、お客様には見せません。お客様からのメールは、この確かめの結果にかかわらず受け付けます (中継サービスが不合格のメールを捨てる前提)。

## ログインなどの試行の回数の制限

総当たりとメールの送りつけと AI の使いすぎを防ぐため、次の試行を数え、上限に達したら `429 Too Many Requests` と `Retry-After` を返します。時間が過ぎれば自然に解け、管理者の操作は要りません。

| 試行 | アカウント (メールアドレス) ごと | 送り元の IP アドレスごと | 数える時間 |
| --- | --- | --- | --- |
| ログインの失敗 | 5 回 | 50 回 | 15 分 |
| パスワードの再設定のメール | 3 回 | 20 回 | 1 時間 |
| AI アシスタントへの質問 | 60 回 (利用者ごと) | 600 回 | 1 時間 |

ログインは、確かめる前に試行として数え、成功するとそのアカウントの試行を数え直します。同時に送られた試行も、数えるのと記録するのを 1 つずつ順に行うので、上限を超えません。送り元の IP アドレスは `X-Forwarded-For` から取ります。nginx の前にロードバランサーを置くときは、nginx が `X-Forwarded-For` を引き継ぐ (`real_ip` の設定でロードバランサーを信頼する) ようにします。そうしないと、すべての利用者が同じ IP アドレスに見え、IP アドレスごとの上限に早く達します。

ログインの失敗、パスワードの再設定と登録の試行、上限で断った試行は、種類と送り元の IP アドレスをアプリのログ (`INFO`、ロガーは `AttemptLimits`) に出します。アカウントのメールアドレスは出しません。

## 死活監視

| URL | ポート | 内容 |
| --- | --- | --- |
| `/livez` | アプリ (`8080`、nginx からも転送) | プロセスが動いているか |
| `/readyz` | アプリ (`8080`、nginx からも転送) | 要求を受けられるか (DB を含む)。外形監視とロードバランサーの確認に使う |
| `/actuator/prometheus` | `MANAGEMENT_PORT` (`8081`) | Prometheus の形式のメトリクス (要求の数と時間、JVM など) |

`/livez`・`/readyz` は状態 (`{"status":"UP"}`) だけを返し、内訳は出しません。メトリクスのポートはアプリと同じネットワークの中からだけ読めるようにし、外には公開しません。

## バックアップと復元

DB (PostgreSQL) が、依頼・添付ファイル・設定のすべてを持ちます。バックアップは DB のダンプ (`pg_dump` の custom 形式) で取ります。compose で動かすサーバーでは、リポジトリのディレクトリで次を使います。compose のファイルを足して動かしているときは、`COMPOSE="docker compose -f compose.yaml -f deploy/compose.deploy.yaml"` のように渡します (GitHub Actions でデプロイした VM は `.env` の `COMPOSE_FILE` で決まるので要りません)。

| スクリプト | 内容 |
| --- | --- |
| `deploy/backup.sh <ディレクトリ> [残す日数]` | ダンプを `my-itsm-<日時>.dump` で書き、残す日数 (既定 14 日) より古いダンプを消す |
| `deploy/restore.sh <ダンプ> [DB の名前]` | DB の名前を省くと、バックエンドを止め、今の DB を作り直してダンプから戻し、バックエンドを起動する。名前を渡すと、その名前の別の DB に戻す (今の DB は触らない) |
| `deploy/restore-drill.sh <ディレクトリ>` | バックアップを取り、別の DB に戻して、すべての表の行の数が今の DB と同じかを確かめ、別の DB を消す (復元の訓練) |

- 毎日のバックアップは、サーバーの cron などで `deploy/backup.sh` を動かし、出来たダンプをサーバーの外 (オブジェクトストレージなど) にも写します。写し先と保管の期間は、ホスティング先と費用が決まってから決めます。
- 復元の訓練は CI でも毎回動かします (E2E のジョブ。API のファジングの後に、バックエンドを止めて `deploy/restore-drill.sh` を動かす)。
- ホスティング先のマネージドの PostgreSQL を使うときは、その自動バックアップと任意の時点への復元 (PITR) を使い、このスクリプトは手元への写しと訓練に使います。

## ログ

`prod` では標準出力に 1 行 1 件の JSON (Elastic Common Schema) でログを出します。ホスティング先のログの収集で読み込み、`log.level` が `ERROR` の行で通知します。

nginx のアクセスログ (`frontend/nginx.conf` と `deploy/nginx-https.conf`) は、URL に秘密が入るパス (Webhook とアラートの受け口の秘密、招待とパスワードの再設定のリンクのトークン) を `***` に置き換えて書きます。参照元 (Referer) も同じです。これらのパスでは、つなぎ先に届かないときのエラーログも出しません (エラーログは要求の行をそのまま書くため)。秘密が入るパスを足すときは、`scripts/check-secret-paths.mjs` の指示に従って置き換えの対象に足します。

## 停止

`SIGTERM` を受けると新しい要求を断り、処理中の要求を最大 30 秒待ってから止まります。
