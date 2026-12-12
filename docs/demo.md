# デモの公開

公開の方法は 3 通りあります。

- **VM (GitHub Actions でデプロイ)**: Azure などの Ubuntu の VM に、GitHub Actions がビルドしたイメージを送って compose で起動します。VM は止めない限り動き続けます。VM を差し替えても、リポジトリの変数を変えるだけで同じ手順でデプロイできます。
- **GitHub Codespaces**: GitHub のクラウド上の開発環境で compose を起動し、そのポートを公開します。手元の PC では何も動かさず、使うのはブラウザだけです。社内プロキシの下からでも使えます。
- **手元の PC + Cloudflare のトンネル**: 手元の PC で compose を起動し、トンネルで公開します。トンネルは cloudflared から Cloudflare への接続を使います。プロキシの下ではつながらないことがあります。

## VM (GitHub Actions でデプロイ)

`.github/workflows/deploy.yml` が、main にアプリ (`backend/`、`frontend/`、`compose.yaml`、`deploy/`) の変更がマージされるたびと、手動で起動したとき (Actions の「Deploy」→「Run workflow」) に動きます。リポジトリの変数 `DEPLOY_HOST` が無い間は何もしません。VM が止まっていて SSH のポートに接続できないときは、ビルドもせずに警告を出して終わります (失敗にはしません)。VM を起動したあとに「Run workflow」で実行すると、main の最新をデプロイします。

1. Actions でバックエンドと Web のイメージをビルドし (依存の層は Actions のキャッシュから使う)、`docker save` で 1 つのファイルにする
2. SSH で VM に入り、`deploy/bootstrap.sh` を実行する。Docker と compose が無ければ入れ、ログの量に上限を付け、メモリが 4 GB 未満で swap が無ければ 2 GB の swap を作る。`/opt/my-itsm/.env` に DB のパスワードとメールの受信のトークンを乱数で作る (初回だけ。以後は同じ値を使う)。何度実行しても同じ状態になる
3. イメージと `compose.yaml`、`deploy/` を `/opt/my-itsm` に送り、`deploy/deploy.sh` がイメージを読み込んで `docker compose up --wait` で起動する。古いイメージは消す
4. Actions から `<アプリの URL>/readyz` が応答することを確かめる

VM で動くのは Docker だけで、ビルドはしません。DB のデータは VM の Docker のボリュームにあり、デプロイしても消えません。コンテナは VM を再起動しても自動で起動します。

### 公開されるもの

- アプリ: 既定は `http://<VM の IP>/` (80 番)。下の「HTTPS にする」をすると `https://<DNS 名>/` (443 番) になり、80 番は HTTPS へ転送します
- Mailpit (送ったメールを見る画面) は VM の中 (`127.0.0.1:8025`) だけで開いています。手元から見るときは `ssh -L 8025:localhost:8025 <ユーザー>@<VM の IP>` でつなぎ、http://localhost:8025 を開きます

アプリは開発用のプロファイル (`dev`) で動きます。開発用のサンプルのデータとアカウント (パスワードは `password`) が入るので、URL を知っている人は誰でもログインできます。見せてよいデータだけを入れてください。README に載っている管理者の API トークン (`mitsm_dev-admin-api-token`) も使えるので、URL を知っている人は管理者として操作できます。VM のネットワークの設定 (Azure なら NSG) で、80 番に入れる送信元の IP アドレスを、見せる相手に絞ってください。AI アシスタントの API キーを `.env` に書くと、その人たちの質問の費用もかかります。

### 初めに一度だけすること

VM のユーザー名を `azureuser`、IP を `203.0.113.10` (例) として書きます。

1. デプロイ専用の鍵を手元で作る (パスフレーズは付けない)

   ```bash
   ssh-keygen -t ed25519 -N "" -C my-itsm-deploy -f my-itsm-deploy
   ```

2. 公開鍵を VM に登録する

   ```bash
   cat my-itsm-deploy.pub | ssh azureuser@203.0.113.10 'cat >> ~/.ssh/authorized_keys'
   ```

3. VM のホスト鍵を取る (Actions が別の VM につながっていないかを確かめるのに使う)

   ```bash
   ssh-keyscan 203.0.113.10 > known_hosts.txt
   ```

4. GitHub のリポジトリの「Settings」→「Secrets and variables」→「Actions」に登録する。[GitHub CLI](https://cli.github.com/) を使うときは下のコマンドで登録できる

   | 種類 | 名前 | 値 |
   | --- | --- | --- |
   | Secret | `DEPLOY_SSH_KEY` | 秘密鍵 `my-itsm-deploy` の中身 |
   | Variable | `DEPLOY_HOST` | `203.0.113.10` |
   | Variable | `DEPLOY_USER` | `azureuser` |
   | Variable | `DEPLOY_KNOWN_HOSTS` | `known_hosts.txt` の中身 |
   | Variable (任意) | `DEPLOY_SSH_PORT` | SSH のポート。既定は `22` |
   | Variable (任意) | `DEPLOY_BASE_URL` | アプリの URL (メールのリンクに使う)。既定は `http://<DEPLOY_HOST>`。`https://` で始めると HTTPS で公開する (下の「HTTPS にする」) |

   ```bash
   gh secret set DEPLOY_SSH_KEY < my-itsm-deploy
   gh variable set DEPLOY_HOST --body 203.0.113.10
   gh variable set DEPLOY_USER --body azureuser
   gh variable set DEPLOY_KNOWN_HOSTS < known_hosts.txt
   ```

5. Azure のネットワーク セキュリティ グループの受信の規則で、80 番 (アプリ) と 22 番 (SSH) を開ける。Actions の実行環境の IP は決まっていないので、22 番の送信元は「Any」にする。SSH は公開鍵の認証だけにしておく (Azure で鍵を選んで作った VM は、パスワードでは入れない)
6. Actions の「Deploy」→「Run workflow」で実行する。初回は Docker のインストールとビルドがあるので 10 分ほどかかる

`DEPLOY_USER` は、パスワードなしで `sudo` を使えるユーザーにします (Azure の VM を作ったときのユーザーはそうなっています)。

### HTTPS にする

費用はかかりません。Azure の公開 IP に付けられる無料の DNS 名 (`<ラベル>.<リージョン>.cloudapp.azure.com`) を使い、証明書は nginx の [ACME モジュール](https://nginx.org/en/docs/http/ngx_http_acme_module.html) が Let's Encrypt から無料で取って、期限の前に自動で更新します。

1. Azure ポータルで VM の「パブリック IP アドレス」を開き、「構成」の「DNS 名ラベル」に名前 (例: `my-itsm-demo`) を入れて保存する。`my-itsm-demo.japaneast.cloudapp.azure.com` のような DNS 名ができる
2. ネットワーク セキュリティ グループの受信の規則で、443 番 (TCP。HTTP/3 も使うなら UDP も) を送信元「Any」で開ける。80 番は証明書の取得 (Let's Encrypt からの確認) と HTTPS への転送に使うので、開けたままにする
3. リポジトリの変数 `DEPLOY_BASE_URL` を `https://<DNS 名>` にする (`gh variable set DEPLOY_BASE_URL --body https://my-itsm-demo.japaneast.cloudapp.azure.com`)
4. Actions の「Deploy」→「Run workflow」で実行する

`DEPLOY_BASE_URL` が `https://` で始まると、`deploy/deploy.sh` が `deploy/compose.https.yaml` を足して、nginx のプロキシ (`deploy/nginx-https.conf`) を Web の前に置きます。プロキシが 80 番と 443 番を受け、80 番への接続は HTTPS へ転送し、Web はポートを公開しません。証明書の名前は `DEPLOY_BASE_URL` のホスト名で、`deploy/deploy.sh` が `.env` の `APP_HOST` に書きます。証明書は Docker のボリューム (`acme-state`) に残るので、デプロイのたびには取り直しません。HTTP に戻すときは、`DEPLOY_BASE_URL` を消して「Run workflow」を実行します (プロキシは止まって消え、Web が 80 番に戻ります)。

### VM を差し替える

新しい VM で上の 2 と 3 をして、`DEPLOY_HOST` と `DEPLOY_KNOWN_HOSTS` (ユーザー名が違えば `DEPLOY_USER` も) を書き換え、「Run workflow」で実行します。新しい VM には Docker の準備から自動でされます。DB のデータは前の VM に残り、新しい VM には移りません (新しい VM は開発用のデータから始まります)。

### VM の上で操作する

```bash
cd /opt/my-itsm
sudo docker compose ps
sudo docker compose logs --follow backend
```

使う compose のファイルは、デプロイのときに `.env` の `COMPOSE_FILE` に書くので、`-f` を並べる必要はありません。

DB のパスワードなどは `/opt/my-itsm/.env` (root だけが読める) にあります。データを消して初めからにするときは、`down --volumes` してから「Run workflow」を実行します。

## GitHub Codespaces

`.devcontainer/devcontainer.json` に設定があります。Docker の入った 4 コア・16 GB のマシンで起動し、起動のたびに `docker compose up --build --detach --wait` を実行します。

### 費用

個人のアカウントには毎月の無料枠があります (GitHub Free でコア時間 120 時間・ストレージ 15 GB)。4 コアのマシンは 1 時間で 4 コア時間を使うので、無料で動かせるのは月 30 時間です。無料枠を超えた分は 1 時間 0.36 ドルです。支払い方法を登録していなければ、無料枠を使い切った時点で止まり、課金はされません。止めている間は、ストレージの分だけが使われます。

### 始める

1. GitHub のリポジトリの画面で「Code」→「Codespaces」→「Create codespace on main」を選ぶ。2 回目からは、一覧から前の codespace を開く
2. ブラウザで開く VS Code の画面で、compose の起動が終わるまで待つ。初回はイメージのビルドがあるので 10 分ほどかかる。進み具合は「View Creation Log」で見られる
3. 下のパネルの「PORTS」タブで、`8080` (my-itsm) を右クリックし、「Port Visibility」→「Public」にする
4. 「Forwarded Address」の `https://<codespace の名前>-8080.app.github.dev` を見せる相手に渡す

公開の設定は devcontainer.json では指定できないので、codespace を作るたびに 3 の操作が要ります。`8025` (Mailpit) は Private のままにします。Private のポートは codespace の持ち主しか開けないので、メールはその画面で見せます。

### 止まらないようにする

codespace は、操作がないまま一定の時間がたつと止まります (既定は 30 分)。公開した URL へのアクセスだけでは、操作とみなされません。デモの間は次のどちらかをします。

- GitHub の「Settings」→「Codespaces」→「Default idle timeout」を最大の 240 分にする
- ターミナルで `docker compose logs --follow web` を開いておく。アクセスのたびに nginx のログが出力され、ターミナルの出力は操作とみなされる

どちらの場合も、1 つの codespace は起動から 12 時間で止まります。

### 終える

「Code」→「Codespaces」の一覧で、その codespace を「Stop codespace」にします。止めるとコア時間は使われません。データは次に起動したときも残ります。いらなくなったら「Delete」します。

## 手元の PC + Cloudflare の Quick Tunnel

手元の PC で compose を起動し、Cloudflare の [Quick Tunnel](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/) でインターネットに公開します。アカウントは要らず、無料です。公開されるのは PC で起動している間だけで、URL は起動のたびに変わる `https://….trycloudflare.com` です。プロファイルを付けない普段の `docker compose up` ではトンネルは起動しません。

```bash
docker compose --profile demo up --build --detach --wait
docker compose logs tunnel | grep -o 'https://[a-z0-9-]*\.trycloudflare\.com'
```

表示された URL を見せる相手に渡します。終えるときは `docker compose --profile demo down` です。

Quick Tunnel は Server-Sent Events を通さないため、ほかの人の操作は、画面の移動や再読み込み、`/api/updates` の接続の張り直し (5 分ごと) のときに反映されます。同時に処理できるリクエストは 200 件までで、稼働の保証はありません。

## 注意

- **URL を知っていれば誰でも開け、開発用アカウント (パスワードはすべて `password`) でログインできます。** URL は見せる相手にだけ渡し、デモが終わったらすぐ止めます。データは compose の `db-data` ボリュームに残るので、見られて困るものは入れません。
- **メールは外に送られません。** 通知メールは Mailpit に届き、PC の http://localhost:8025 (Codespaces ではポート `8025` の Forwarded Address) で読めます。デモではこの画面を見せます。メールの本文のリンクは `app.base-url` (`http://localhost:8080`) を指します。
- **メールでの受付は試せません。** メールの中継サービスがないためです。README.md の `curl` で、受付のメールを手で送ることはできます。
