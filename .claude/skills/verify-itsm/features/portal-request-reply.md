# 依頼を出して返信を受ける

お客様がサービスのポータルで依頼を出し、エージェントがキューで見つけて返信し、お客様が自分の依頼の画面でその返信を読む。

## Sub-features

- `request-submit` ポータルのリクエストタイプから依頼を出す。
- `request-queue` 担当の決まっていない依頼がエージェントのキューに出る。
- `request-reply` エージェントの返信が、お客様の依頼の画面に出る。

## How to get to it (user POV)

- お客様: ヘルプセンター → サービス (ネットワーク) → リクエストタイプ (通信の障害)。直接は `portal/NET`。
- エージェント: メニューの「キュー」。最初のビューは「自分の担当」なので、空なら「未割り当ての依頼を見る」。依頼は `queue/<キー>`。
- お客様の依頼の画面: メニューの「依頼の状況」→ 依頼。直接は `requests/<キー>`。

## Driving it with drive.mjs

Preconditions:

- `doctor.sh` が通る。

- **一通り.** `drive.mjs portal-request-reply`。最後に `PASSED`。
- **出す.** `signIn('customer', 'portal/NET')`、リンク `/通信の障害/`、`件名` と `影響の大きさ` (`自分だけ`) を入れて `送信`。URL が `/requests/NET-<番号>` になり、件名の見出しが出る。
- **見つける.** `signIn('agent', 'queue')`、テキスト `未割り当ての依頼を見る`、件名を含むリンクが出る。
- **返信する.** `queue/<キー>` を開き、テキストボックス `返信` に入れてボタン `返信する`。その文の一覧の項目が出る。
- **読む.** `signIn('customer', 'requests/<キー>')`、返信の文が「やり取り」に出る。`api/requests/<キー>` をエージェントとして `save` する。

## Gotchas

- 「未割り当ての依頼を見る」は `getByRole('button')` では見つからない。テキストで探す。
- 依頼はお客様の組織 (サンプル商事) に共有された状態で作られる。共有の既定を変えた変更では、customer2 にも見えることを別に確かめる。
- 通知のメールは Mailpit に届くが、`dev` モードでは Mailpit のポートが毎回変わる (Testcontainers)。メールを確かめるなら `compose` で http://localhost:8025 を見る。
