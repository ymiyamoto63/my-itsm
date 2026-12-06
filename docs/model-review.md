# モデルの見直しの記録

ドメインモデルや DB のモデルを足す・変える・消す PR ごとに、モデル全体を見直した結果を記録する。手順と書き方は `.claude/skills/model-review/SKILL.md`。モデルを変えたのに新しい記録が無いと、`scripts/check-model-review.mjs` が CI を落とす。新しい記録は先頭に足す。

## 2026-12-06 資産に顧客を持たせる (フェーズ 39-1)

- 変えたもの: V113 で `assets` に顧客企業 (`company_id`) と組織 (`organization_id`) を足し、名前の一意を顧客ごとにした。ドメインの型 `Asset`・`AssetDraft` に顧客を足し、依頼の共有先の `SharingTarget` と契約の相手の `ContractParty` を 1 つの `CustomerScope` (と識別子の `CustomerScopeId`) にまとめ、それを持つ `Contract` と `ServiceRequest` の項目の型を変えた。`Memberships` は `CustomerScopeId` で判定する
- 重複した概念: 契約の相手、依頼の共有先、資産の顧客は、どれも「顧客企業か組織のどちらか」で同じなので、型を 1 つにした (`SharingTarget` と `ContractParty` は同じ形だった)。資産の利用者 (`owner_id`、人) と資産の顧客 (企業・組織) は、意味が違うので両方残す
- 不要な実体: 資産の顧客を、利用者の所属から求める案と比べた。利用者のいない機器 (ファイアウォール、回線) が多く、利用者の組織も複数あり得るので、列で持つ。DB の論理名「持ち主」は画面の「利用者」にそろえた
- 複雑さ: 顧客は契約と同じ 2 段 (企業か組織) にし、拠点ごとの除外や複数の顧客の共有は足さなかった。見える範囲の判定は、契約から求める担当の範囲 (`CustomerReach`) をそのまま使う
- 用語: 画面・マニュアル・用語集・DB の論理名を「顧客」「利用者」「自社の資産」にそろえ、用語集に「資産の顧客」を足した

## 2026-12-05 重なった概念と過剰な複雑さの点検

- 変えたもの: この記録の仕組みを足す前の点検。V110 から V112 (PR #220 から #226)。経緯は `docs/roadmap.md` の「重なった概念と過剰な複雑さの点検 (2026-12-05)」
- 重複した概念: SLA の初回応答・解決と独自の指標を 1 つの「指標」に、依頼どうしの結び付き (原因の問題、恒久対策の変更) を関連する依頼の種類にまとめた。監視ツールの入口は、同じキーをまとめるのをアラートの受け口だけにした
- 不要な実体: `webhook_alerts`、`service_sla_goals`、`plan_sla_metric_goals`、`service_requests.problem_id`、`problem_records.fix_change_id` を消した
- 複雑さ: SLA の測り方 (`SlaClock` と `CustomSlaClock`) と上書きの表を 1 つにした
- 用語: 画面・マニュアル・用語集・DB の論理名の呼び名を「リクエストタイプ」「報告者」「お客様」にそろえ、古い呼び名は `scripts/check-retired-words.mjs` が検出する
