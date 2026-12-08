# Copilot Studio からつなぐ

Microsoft Copilot Studio のエージェントに、サービスデスクの MCP サーバー (`/api/mcp`) をツールとして足す手順。エージェントを使う人は、それぞれ自分のアカウントでサービスデスクにつなぎ、自分が画面で見られるものだけをエージェントが読む。

この手順は、Microsoft の資料とサービスデスクの実装から書いたもので、実際の Copilot Studio ではまだ試していない。確かめることは最後の節にまとめた。

## 前提

- サービスデスクが、インターネットから https で届く URL で動いている (`APP_BASE_URL` にその URL を設定する。手元の http://localhost では Copilot Studio から届かない)
- Copilot Studio を使える Microsoft 365 の契約と、エージェントを編集できる権限がある
- 環境のデータ ポリシーで、カスタムのコネクタ (MCP サーバーはコネクタとしてつながる) が止められていない

## つなぎ方

1. Copilot Studio でエージェントを開き、ツールを足す画面で「新しいツール」から Model Context Protocol を選ぶ。
2. サーバーの名前と説明を入れ、サーバーの URL に `https://<サービスデスクの URL>/api/mcp` を入れる。
3. 認証は OAuth 2.0 の「動的検出」(Dynamic discovery) を選んで作る。Copilot Studio は次の順にたどる。
   - `/api/mcp` の 401 の `WWW-Authenticate` が示す `/.well-known/oauth-protected-resource/api/mcp`
   - 認可サーバーの情報 `/.well-known/oauth-authorization-server`
   - クライアントの登録 `POST /api/oauth/clients` (秘密を求められれば `client_secret` を返す)
4. 接続を作ると、ブラウザでサービスデスクの「アプリの接続」の画面が開く。ログインして、アプリの名前を確かめて「許可する」を押す。
5. ツールの一覧に `search_articles`、`get_request`、`list_my_requests`、`list_request_forms`、`create_request`、`reply_to_request` が出ることを確かめる。書き込みの 2 つは、Copilot Studio のツールの設定で、使う前に利用者に確かめるようにする。

動的検出が使えないときは「手動」(Manual) を選び、次の値を入れる。クライアントは先に `POST /api/oauth/clients` で登録しておく (戻り先には、Copilot Studio が表示するコールバックの URL を入れ、`"token_endpoint_auth_method": "client_secret_post"` を付けて秘密を受け取る)。

| 項目 | 値 |
| --- | --- |
| クライアント ID / シークレット | 登録の応答の `client_id` / `client_secret` |
| 認可 URL | `https://<サービスデスクの URL>/oauth/authorize` |
| トークン URL | `https://<サービスデスクの URL>/api/oauth/token` |
| 更新 URL | トークン URL と同じ (トークンに期限が無いので使われない) |
| スコープ | 空 |

## 渡るもの

- 許可すると、その人の API トークンが 1 つ増える (名前は登録したアプリの名前)。アカウントの画面で取り消すと、エージェントは使えなくなる
- トークンに期限は無い。リフレッシュトークンは出さない
- 依頼を作る・返信するツールは、つないだ人が画面でできることだけをする

## Copilot Studio で確かめること

- 動的検出が、保護されたリソースの情報 (RFC 9728) と認可サーバーの情報 (RFC 8414) をこの順でたどるか
- 登録で求める `token_endpoint_auth_method` (`none`、`client_secret_post`、`client_secret_basic` のどれか)
- PKCE (S256) を送るか (サービスデスクは PKCE の無い要求を断る)
- `resource` (RFC 8707) を送るか (受け取るが使わない)
- コールバックの URL の形 (https であること)
- Teams や Microsoft 365 Copilot に公開したエージェントで、使う人ごとに接続の画面が開くか
- 応答の大きさの上限 (記事の本文が長いとき)
