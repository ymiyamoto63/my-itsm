# デモの公開

公開の方法は 2 通りあります。

- **GitHub Codespaces**: GitHub のクラウド上の開発環境で compose を起動し、そのポートを公開します。手元の PC では何も動かさず、使うのはブラウザだけです。社内プロキシの下からでも使えます。
- **手元の PC + Cloudflare のトンネル**: 手元の PC で compose を起動し、トンネルで公開します。トンネルは cloudflared から Cloudflare への接続を使います。プロキシの下ではつながらないことがあります。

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

## 手元の PC + Cloudflare のトンネル

手元の PC で compose を起動し、Cloudflare のトンネルでインターネットに公開します。公開されるのは PC で起動している間だけです。方法は 2 つあります。

| | Quick Tunnel | 名前付きのトンネル |
| --- | --- | --- |
| 必要なもの | なし | Cloudflare のアカウントと、Cloudflare に登録したドメイン |
| 費用 | 無料 | ドメイン代だけ (トンネルは無料) |
| URL | 起動のたびに変わる `https://….trycloudflare.com` | 固定 (`https://demo.<ドメイン>` など) |
| リアルタイム更新 | 遅れる (下記) | すぐ反映される |
| compose のプロファイル | `demo` | `demo-named` |

どちらも、プロファイルを付けない普段の `docker compose up` ではトンネルは起動しません。

### Quick Tunnel

[Quick Tunnel](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/) はアカウントなしで使えます。

```bash
docker compose --profile demo up --build --detach --wait
docker compose logs tunnel | grep -o 'https://[a-z0-9-]*\.trycloudflare\.com'
```

表示された URL を見せる相手に渡します。終えるときは `docker compose --profile demo down` です。

Quick Tunnel は Server-Sent Events を通さないため、ほかの人の操作は、画面の移動や再読み込み、`/api/updates` の接続の張り直し (5 分ごと) のときに反映されます。同時に処理できるリクエストは 200 件までで、稼働の保証はありません。

### 名前付きのトンネル

#### 1. ドメインを取得する (初回だけ)

ドメインの購入は支払いを伴うので、本人が Cloudflare のダッシュボードで行います。

1. [Cloudflare のダッシュボード](https://dash.cloudflare.com/) にログインし、「Domain Registration」→「Register Domains」を開く
2. 使いたい名前を検索し、表示される年額を見て選ぶ。Cloudflare Registrar は仕入れ値で売っていて、`.com` などは年 10 ドル前後。価格は TLD ごとに違い、2 年目以降の更新料も表示される
3. 支払い情報と連絡先を入れて購入する。購入したドメインは自動的にそのアカウントのゾーンになり、DNS の設定は要らない

ほかの登録業者で取ったドメインも、ネームサーバーを Cloudflare に向ければ使えます。

#### 2. トンネルを作る (初回だけ)

1. ダッシュボードの「Zero Trust」→「Networks」→「Tunnels」で「Create a tunnel」を選び、種類は「Cloudflared」にする
2. 名前 (例: `my-itsm-demo`) を付けて保存する。インストール方法の画面に出るコマンドの `--token` の後ろの文字列 (トークン) を控える。インストールは不要 (compose が cloudflared を起動する)
3. 「Public Hostname」(「Published application routes」) に次を設定して保存する
   - Subdomain: `demo` など、Domain: 取得したドメイン
   - Service: Type `HTTP`、URL `web:80`
   - アーキテクチャ図も公開するなら、もう 1 つ `map` → `map:80` を足す (下の「アーキテクチャ図の公開」)
4. リポジトリの直下の `.env` (Git の管理外) にトークンを書く

```bash
echo 'CLOUDFLARE_TUNNEL_TOKEN=<控えたトークン>' >> .env
```

#### 3. 公開する

```bash
docker compose --profile demo-named up --build --detach --wait
```

`https://demo.<ドメイン>` で開けます。終えるときは `docker compose --profile demo-named down` です。URL は次に起動したときも同じです。

見せる相手を限りたいときは、「Zero Trust」→「Access」でこのホスト名にアプリケーションを作り、許可するメールアドレスを指定します (50 人までは無料)。開く人はメールに届くコードでログインしてから画面に進みます。

## アーキテクチャ図の公開

`floorplan/` のアーキテクチャ図も、同じ仕組みで公開できます。`node floorplan/serve.mjs` の画面 (http://127.0.0.1:4378) をそのままトンネルに通すことはしません。このサーバーは、画面の質問欄から PC の Claude Code や Codex を自分のアカウントで動かすためのものです。`127.0.0.1` と `localhost` 以外の宛先からの接続を拒否するため、トンネル経由では開けません。代わりに、質問欄がなく PC のパスも含まない共有用のコピー (`--export`) を作り、それを `map` サービス (nginx) で配信します。

```bash
node scripts/check-floorplan.mjs --export
```

`floorplan/public/` に図 (`index.html`) と DB 設計 (`db.html`、論理設計の ER 図と物理設計) ができます。DB 設計は公開した URL の `/db.html` で開けます (図の「DB マイグレーション」の詳細にも書いてあります)。DB 設計を作るために Docker で使い捨ての PostgreSQL を起動します。

Quick Tunnel で図だけを公開する (アプリは起動しない):

```bash
docker compose --profile map up --detach
docker compose logs map-tunnel | grep -o 'https://[a-z0-9-]*\.trycloudflare\.com'
```

終えるときは `docker compose --profile map down` です。

名前付きのトンネルでは、`demo-named` プロファイルが `map` サービスも起動します。トンネルの「Public Hostname」に、もう 1 つ `map.<ドメイン>` → Type `HTTP`、URL `map:80` を足します。同じトークンのままで、`https://map.<ドメイン>` で開けます。図にはコードの構成 (ファイル、エンドポイント、その説明) と DB のスキーマがすべて載っています。そのため Access でこのホスト名も見せる相手を限ります。

図を作り直したら、またはマイグレーションを足したら `--export` をもう一度実行します。`map` サービスはファイルを読み直すので、再起動は要りません。

## 注意

- **URL を知っていれば誰でも開け、開発用アカウント (パスワードはすべて `password`) でログインできます。** URL は見せる相手にだけ渡し、デモが終わったらすぐ止めます。名前付きのトンネルは URL が変わらないので、上の Access で相手を限るのがおすすめです。データは compose の `db-data` ボリュームに残るので、見られて困るものは入れません。
- **メールは外に送られません。** 通知メールは Mailpit に届き、PC の http://localhost:8025 (Codespaces ではポート `8025` の Forwarded Address) で読めます。デモではこの画面を見せます。メールの本文のリンクは `app.base-url` (`http://localhost:8080`) を指します。
- **メールでの受付は試せません。** メールの中継サービスがないためです。README.md の `curl` で、受付のメールを手で送ることはできます。
