# モデルの見直しの記録

ドメインモデルや DB のモデルを足す・変える・消す PR ごとに、モデル全体を見直した結果を記録する。手順と書き方は `.claude/skills/model-review/SKILL.md`。モデルを変えたのに新しい記録が無いと、`scripts/check-model-review.mjs` が CI を落とす。新しい記録は先頭に足す。

## 2026-12-05 重なった概念と過剰な複雑さの点検

- 変えたもの: この記録の仕組みを足す前の点検。V110 から V112 (PR #220 から #226)。経緯は `docs/roadmap.md` の「重なった概念と過剰な複雑さの点検 (2026-12-05)」
- 重複した概念: SLA の初回応答・解決と独自の指標を 1 つの「指標」に、依頼どうしの結び付き (原因の問題、恒久対策の変更) を関連する依頼の種類にまとめた。監視ツールの入口は、同じキーをまとめるのをアラートの受け口だけにした
- 不要な実体: `webhook_alerts`、`service_sla_goals`、`plan_sla_metric_goals`、`service_requests.problem_id`、`problem_records.fix_change_id` を消した
- 複雑さ: SLA の測り方 (`SlaClock` と `CustomSlaClock`) と上書きの表を 1 つにした
- 用語: 画面・マニュアル・用語集・DB の論理名の呼び名を「リクエストタイプ」「報告者」「お客様」にそろえ、古い呼び名は `scripts/check-retired-words.mjs` が検出する
