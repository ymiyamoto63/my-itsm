---
name: floorplan-update
description: floorplan のアーキテクチャ図を作り直す手順。ユーザーが図の更新を明示的に頼んだときだけ使う。
---

1. floorplan のプラグインは常には入れない。作り直すときだけ `claude plugin marketplace add haydenschmitty/floorplan && claude plugin install floorplan@floorplan` で入れる。
2. 「floorplan を更新して」の依頼として floorplan のスキルで作り直す。サブエージェントに分ける場合は、`model` に `sonnet` を指定する。
3. 最後に `node scripts/check-floorplan.mjs` で、すべてのファイルとエンドポイントが部品に入り説明があることを確かめる。
