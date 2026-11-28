# デモの公開

手元の PC で compose を起動し、[Cloudflare の Quick Tunnel](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/) でインターネットに公開します。費用はかからず、Cloudflare のアカウントもドメインも要りません。公開されるのは PC で起動している間だけです。

## 始める

```bash
docker compose --profile demo up --build --detach --wait
docker compose logs tunnel | grep -o 'https://[a-z0-9-]*\.trycloudflare\.com'
```

表示された `https://….trycloudflare.com` を見せる相手に渡します。ログインには README.md の開発用アカウントを使います。

`demo` プロファイルは `tunnel` サービス (cloudflared) を足すだけで、ほかのサービスは普段の compose と同じです。プロファイルを付けない `docker compose up` ではトンネルは起動しません。

## 終える

```bash
docker compose --profile demo down
```

トンネルを止めると URL は使えなくなります。次に起動したときは別の URL になります。

## 注意

- **URL を知っていれば誰でも開け、開発用アカウント (パスワードはすべて `password`) でログインできます。** URL は見せる相手にだけ渡し、デモが終わったらすぐ止めます。データは compose の `db-data` ボリュームに残るので、見られて困るものは入れません。
- **リアルタイム更新は遅れます。** Quick Tunnel は Server-Sent Events を通さないため、ほかの人の操作は、画面の移動や再読み込み、`/api/updates` の接続の張り直し (5 分ごと) のときに反映されます。即時に反映させたいときは、Cloudflare のアカウントと Cloudflare に登録したドメインで、名前付きのトンネル (Cloudflare Tunnel) を作ります。
- **メールは外に送られません。** 通知メールは Mailpit に届き、PC の http://localhost:8025 で読めます。デモではこの画面を見せます。メールの本文のリンクは `app.base-url` (`http://localhost:8080`) を指します。
- **メールでの受付は試せません。** メールの中継サービスがないためです。README.md の `curl` で、受付のメールを手で送ることはできます。
- 同時に処理できるリクエストは 200 件までで、稼働の保証はありません。
