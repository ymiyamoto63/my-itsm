# デモの公開

手元の PC で compose を起動し、Cloudflare のトンネルでインターネットに公開します。公開されるのは PC で起動している間だけです。方法は 2 つあります。

| | Quick Tunnel | 名前付きのトンネル |
| --- | --- | --- |
| 必要なもの | なし | Cloudflare のアカウントと、Cloudflare に登録したドメイン |
| 費用 | 無料 | ドメイン代だけ (トンネルは無料) |
| URL | 起動のたびに変わる `https://….trycloudflare.com` | 固定 (`https://demo.<ドメイン>` など) |
| リアルタイム更新 | 遅れる (下記) | すぐ反映される |
| compose のプロファイル | `demo` | `demo-named` |

どちらも、プロファイルを付けない普段の `docker compose up` ではトンネルは起動しません。

## Quick Tunnel

[Quick Tunnel](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/) はアカウントなしで使えます。

```bash
docker compose --profile demo up --build --detach --wait
docker compose logs tunnel | grep -o 'https://[a-z0-9-]*\.trycloudflare\.com'
```

表示された URL を見せる相手に渡します。終えるときは `docker compose --profile demo down` です。

Quick Tunnel は Server-Sent Events を通さないため、ほかの人の操作は、画面の移動や再読み込み、`/api/updates` の接続の張り直し (5 分ごと) のときに反映されます。同時に処理できるリクエストは 200 件までで、稼働の保証はありません。

## 名前付きのトンネル

### 1. ドメインを取得する (初回だけ)

ドメインの購入は支払いを伴うので、本人が Cloudflare のダッシュボードで行います。

1. [Cloudflare のダッシュボード](https://dash.cloudflare.com/) にログインし、「Domain Registration」→「Register Domains」を開く
2. 使いたい名前を検索し、表示される年額を見て選ぶ。Cloudflare Registrar は仕入れ値で売っていて、`.com` などは年 10 ドル前後。価格は TLD ごとに違い、2 年目以降の更新料も表示される
3. 支払い情報と連絡先を入れて購入する。購入したドメインは自動的にそのアカウントのゾーンになり、DNS の設定は要らない

ほかの登録業者で取ったドメインも、ネームサーバーを Cloudflare に向ければ使えます。

### 2. トンネルを作る (初回だけ)

1. ダッシュボードの「Zero Trust」→「Networks」→「Tunnels」で「Create a tunnel」を選び、種類は「Cloudflared」にする
2. 名前 (例: `my-jsm-demo`) を付けて保存する。インストール方法の画面に出るコマンドの `--token` の後ろの文字列 (トークン) を控える。インストールは不要 (compose が cloudflared を起動する)
3. 「Public Hostname」(「Published application routes」) に次を設定して保存する
   - Subdomain: `demo` など、Domain: 取得したドメイン
   - Service: Type `HTTP`、URL `web:80`
4. リポジトリの直下の `.env` (Git の管理外) にトークンを書く

```bash
echo 'CLOUDFLARE_TUNNEL_TOKEN=<控えたトークン>' >> .env
```

### 3. 公開する

```bash
docker compose --profile demo-named up --build --detach --wait
```

`https://demo.<ドメイン>` で開けます。終えるときは `docker compose --profile demo-named down` です。URL は次に起動したときも同じです。

見せる相手を限りたいときは、「Zero Trust」→「Access」でこのホスト名にアプリケーションを作り、許可するメールアドレスを指定します (50 人までは無料)。開く人はメールに届くコードでログインしてから画面に進みます。

## 注意

- **URL を知っていれば誰でも開け、開発用アカウント (パスワードはすべて `password`) でログインできます。** URL は見せる相手にだけ渡し、デモが終わったらすぐ止めます。名前付きのトンネルは URL が変わらないので、上の Access で相手を限るのがおすすめです。データは compose の `db-data` ボリュームに残るので、見られて困るものは入れません。
- **メールは外に送られません。** 通知メールは Mailpit に届き、PC の http://localhost:8025 で読めます。デモではこの画面を見せます。メールの本文のリンクは `app.base-url` (`http://localhost:8080`) を指します。
- **メールでの受付は試せません。** メールの中継サービスがないためです。README.md の `curl` で、受付のメールを手で送ることはできます。
