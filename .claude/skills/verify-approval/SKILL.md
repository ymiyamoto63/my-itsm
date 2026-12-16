---
name: verify-approval
description: 依頼の承認 (決裁、承認者の追加・削除、代理) や顧客の会社・組織の所属を変えたときに、承認のモデル検査と Alloy の検査で、どの順に割り込んでも承認待ちのまま進めなくならないことを確かめる。Approvals、ApproverRoster、PendingApproval、AbsenceDelegation、RequestApprovals、ApproverScope や承認・組織の表に触れる変更で使う。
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

## 顧客の会社の境界 (Alloy)

`scripts/approval-scope.als` は、ロックの順ではなく「誰が決められるか」を調べる。承認が開いた後に、承認、承認者の追加・削除、顧客が組織を抜ける・入る、スタッフが承認の権限を失う、依頼の共有がどの順に起きても、承認待ちの依頼に決められる人が残るかを見る。

| コード | モデル (`scripts/approval-scope.als`) |
| --- | --- |
| `ApproverScope` の `MAY_DECIDE` | `mayDecide`、`deciding` |
| `JdbcServiceRequests` の `'needed', LEAST(...)` | `needed` |
| `PendingApproval.outcome` (`approvedBy.size() + 1 >= needed`) | `approve` |
| `Approvals.decide` の `reach.mayApprove` (`ItServiceReach`) | `mayApprove`、`ApprovingStaff` |
| `ApproverRoster.add` / `remove` | `addApprover`、`removeApprover` |
| `ApprovalSteps.entered`、`Workflows.checkApprovers` | `approvalOpens` (開いたときに決められる承認者がいるかは確かめない) |
| `organization_members`、`department_members` の変更 | `leaveOrganization`、`joinOrganization`、`staffLosesApproval` |
| `RequestPortal` の共有 | `shareWithOrganization`、`shareWithCompany` |
| `PendingApproval.stuck`、`StuckApprovals` (スタッフに出す止まった承認) | `shownAsStuck` |

```
node --test scripts/approval-scope.test.mjs
```

Java 11 以上が要る (Alloy 6.2.0 の jar は初回に Maven Central から取る)。3 秒ほど。

- 承認者だけで見ると止まる例はいまもある (`openedApprovalHasSomeoneToDecide` などは `expect 1`)。直し方は、止まった承認を自動で通さずスタッフに出すこと (フェーズ 71-1)。`everyWaitingApprovalCanMoveOnOrIsShownAsStuck` (`expect 0`) は、承認待ちの依頼が、まだ決めていない人の誰かが承認できるか、スタッフに止まっていると出るかのどちらかであることを確かめる。前に見つかった 4 つの例は、スタッフに出ないまま止まる例として `expect 0` で残している。`aStaffApproverAddedToAStuckApprovalCanDecide` は、止まった承認にスタッフの承認者を足せば決められることを確かめる。例の中身は `java -jar <jar> exec -c <コマンド名> -t text scripts/approval-scope.als` で手順として読める。
- `waitingApprovalCanMoveOnWhenNobodyMoves` (`expect 0`) は対照。これが見つかるようになったら、モデルかコードに新しい穴がある。
- `codeProblems` の失敗は、モデルの前提にした文がコードから消えたことを表す。意図した変更なら、モデルを直してから `COVERED` を直す。
- 範囲 (利用者 3 人・会社 2 つ・依頼 1 件・承認 1 件・6 手) を広げると数分かかる。CI の範囲は広げない。

## 範囲と前提

- 範囲: `explore` は承認者 3 人・スタッフ 2 人・必要な承認 2 件。`exploreRoster` は承認者 2 人・ほかの人 2 人・必要な承認 2 件・承認者は 3 人まで。これより大きい場合は確かめていない。
- 前提: PostgreSQL の `FOR UPDATE` が同じ依頼の行への操作を 1 つずつにする。承認の段が複数あるとき (`ApprovalSteps`) の段の移り、権限 (`ItServiceReach.mayApprove`)、通知は対象外。
- `COVERED` は各メソッドの最初の文だけを見る。ロックの後に別の依頼を読むような誤りは見ない。
