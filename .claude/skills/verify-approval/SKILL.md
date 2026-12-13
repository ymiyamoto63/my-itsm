---
name: verify-approval
description: 依頼の承認 (決裁、承認者の追加・削除、代理) を変えたときに、承認のモデル検査でどの順に割り込んでも承認待ちのまま進めなくならないことを確かめる。Approvals、ApproverRoster、PendingApproval、AbsenceDelegation、RequestApprovals や承認の表に触れる変更で使う。
---

# 承認のモデル検査

## 守っている約束

- 性質: 承認待ちの依頼は、決裁・承認者の追加と削除・代理の頼みと解除がどの順に割り込んでも、必ず承認か却下にたどり着き、承認は必要な数の別々の人の決裁から来る。
- 破れたときの害: 依頼が承認待ちのまま誰も進められなくなる、または 1 人が 2 人分を承認して承認が通る。

## 使う場面

差分が次の「対象のコード」に触れたら使う。`git diff --stat <同期のコミット>..HEAD -- <対象のファイル>` に何か出れば、前回の確認から対象が変わっている。

## 対象のコード (モデルとの対応)

| コード | モデル (`scripts/approval-model.mjs`) |
| --- | --- |
| `Approvals.decide` (request/application) | `decide`、`rosterMoves` の「approves / declines for」 |
| `ApproverRoster.add` / `remove` (approver/application) | `rosterMoves` の「staff adds / removes」、`intents` の「removes」 |
| `PendingApproval.slotFor` (request/domain) | `slotFor` |
| `PendingApproval.outcome` と `needed` | `decide` の `NEEDED`、`ROSTER.needed` |
| `AbsenceDelegation.delegate` / `clear` (delegation/application) | 「delegates to」「clears the delegation」 |
| `RequestLocks.lock` (依頼の行の `SELECT … FOR UPDATE`) | `explore({ locked: true })` と、ロックの中で 1 手ずつ進む `rosterMoves` |

モデルが 1 手として扱うものは、コードでも 1 回のロックの中で進む。決裁と承認者の追加・削除は最初に依頼の行をロックし (`RequestLocks.lock`、`RequestChanges.editable`)、`slotFor` は決裁済みの人を最初に外す。この前提は `codeProblems` (`COVERED` の表) がコードを読んで確かめる。

- 同期のコミット: `8348758017e5c8a0db3c81e3d94e229f20c94712`

## 流し方

```
node --test scripts/approval-model.test.mjs
```

数秒で終わる (道具はリポジトリの Node だけ)。CI の Repository rules でも流れる。

## 結果の読み方

- `codeProblems` の失敗: コードがモデルの前提から外れた。ロックを外した・順を変えたなどの誤りならコードを戻す。意図した変更なら、モデルに同じ変更を入れ (ロックしない手は `nextStates` のように「読む」と「書く」の 2 手に分ける)、そのモデルで検査が通ることを確かめてから `COVERED` を直す。
- `explore` / `exploreRoster` の失敗: `problems` の `trace` が、初めの状態からその問題までの最短の手順。`a1 APPROVED (reads)` は「a1 の決裁が依頼を読んだ (まだ書いていない)」を表す。手順をコードの呼び出しの順に読み替え、そのとおりに API を呼べば起きるかで、本物の誤りかモデルの誤りかを分ける。コードで起きるなら本物の誤りとしてユーザーに報告する。モデルだけで起きるなら、モデルがコードと違う所を直す。
- 性質を弱めたり、範囲 (人数) を減らしたりして通さない。

## 承認の手順を意図して変えるとき

1. コードの変更をモデルの対応する手に入れる。新しい操作は新しい手として足す。
2. 検査が効いていることを確かめる: 守りを 1 つ外したモデル (例: `locked: false`) で問題が見つかるテストが残っていること。
3. `COVERED` と上の表を直し、モデルがコードを表していると確かめたうえで、同期のコミットをいまのコミットに進める。確かめずに進めない。
4. `scripts/checks.json` の「承認のモデル検査」の説明を直し、`node scripts/verify.mjs` で `docs/checks.md` を作り直す。

## 範囲と前提

- 範囲: `explore` は承認者 3 人・スタッフ 2 人・必要な承認 2 件。`exploreRoster` は承認者 2 人・ほかの人 2 人・必要な承認 2 件・承認者は 3 人まで。これより大きい場合は確かめていない。
- 前提: PostgreSQL の `FOR UPDATE` が同じ依頼の行への操作を 1 つずつにする。承認の段が複数あるとき (`ApprovalSteps`) の段の移り、権限 (`ItServiceReach.mayApprove`)、通知は対象外。
- `COVERED` は各メソッドの最初の文だけを見る。ロックの後に別の依頼を読むような誤りは見ない。
