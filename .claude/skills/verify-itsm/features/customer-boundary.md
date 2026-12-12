# 顧客の組織の境界

お客様は、自分が出した依頼、参加者に加えられた依頼、自分の組織に共有された依頼だけを見られる。別の会社のお客様が依頼の URL を開くと、無いものとして扱われる (API は 404)。

## Sub-features

- `boundary-other-company` 別の会社のお客様 (customer3、サンプル工業) には、サンプル商事の依頼が見えない。
- `boundary-same-org` 同じ組織のお客様 (customer2) には、組織に共有された依頼が見える。

## How to get to it (user POV)

- お客様: `requests/<キー>` を直接開く。メニューの「依頼の状況」。

## Driving it with drive.mjs

Preconditions:

- `doctor.sh` が通る。`portal-request-reply` の手順などで、customer が出した依頼のキーがある。

- **別の会社.** `signIn('customer3', 'requests/<キー>')`。件名が出ず、`page.request.get('api/requests/<キー>')` が 404。
- **同じ組織.** `signIn('customer2', 'requests/<キー>')`。件名の見出しが出る。

## Gotchas

- 404 の応答は `drive.mjs` が「400 以上の応答」として記録し、結果が `NOT PROVEN` になる。この手順では、記録された 404 がその依頼の API だけであることを `log.txt` で確かめて、期待どおりと報告する。
