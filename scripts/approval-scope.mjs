import { spawnSync } from 'node:child_process'
import { createHash } from 'node:crypto'
import { existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { homedir, tmpdir } from 'node:os'
import { join } from 'node:path'

export const MODEL = 'scripts/approval-scope.als'

export const ALLOY = {
  version: '6.2.0',
  url: 'https://repo1.maven.org/maven2/org/alloytools/org.alloytools.alloy.dist/6.2.0/org.alloytools.alloy.dist-6.2.0.jar',
  sha1: 'f399311928e4e9f5cc8a6c09facc36c6dd4f4b9c',
}

export const ALLOY_CACHE = join(process.env.XDG_CACHE_HOME ?? join(homedir(), '.cache'), 'my-itsm-alloy')

export const EXPECTED = {
  openedApprovalHasSomeoneToDecide: { found: true, means: '開いた承認に、決められる承認者が 1 人もいないことがある (ワークフローの承認者が報告者と別の会社の顧客。スタッフに止まった承認として出す)' },
  waitingApprovalCanMoveOn: { found: true, means: '承認者だけでは、誰も決められない、または必要な数が集まったのに待ち続けることがある (自動では通さず、スタッフに止まった承認として出す)' },
  waitingApprovalCanMoveOnWhenItOpensWell: { found: true, means: '開いたときに全員が決められても、承認者や報告者が組織を抜けるか、スタッフが承認の権限を失うと承認者だけでは止まる (スタッフに止まった承認として出す)' },
  waitingApprovalCanMoveOnWhenNobodyMoves: { found: false, means: '開いたときに全員が決められて、誰も組織を出入りせず権限も変わらなければ止まらない (モデルにほかの穴が無いことの対照)' },
  sharingStaysWithinTheReportersCompanies: { found: true, means: '共有した組織・会社は、報告者がその会社を抜けた後も残る' },
  everyWaitingApprovalCanMoveOnOrIsShownAsStuck: { found: false, means: '承認待ちは、承認者の誰かが進められるか、スタッフに止まった承認として出る' },
  aStaffApproverAddedToAStuckApprovalCanDecide: { found: false, means: '止まった承認にスタッフが承認できるスタッフを足すと、その人が決められる' },
  workflowApproverOfAnotherCompany: { found: false, means: '止まる例 1 (ワークフローの承認者が報告者と別の会社の顧客) がスタッフに出ない' },
  approverLeavesAfterTheFirstApproval: { found: false, means: '止まる例 2 (1 人が承認した後、残りの承認者が組織を抜ける) がスタッフに出ない' },
  reporterLeaves: { found: false, means: '止まる例 3 (報告者が組織を抜ける) がスタッフに出ない' },
  onlyStaffApproverLosesApproval: { found: false, means: '止まる例 4 (ただ 1 人のスタッフの承認者が承認の権限を失う) がスタッフに出ない' },
}

export async function alloyJar() {
  const jar = join(ALLOY_CACHE, `org.alloytools.alloy.dist-${ALLOY.version}.jar`)
  if (existsSync(jar) && sha1Of(readFileSync(jar)) === ALLOY.sha1) return jar
  let lastError = null
  for (let attempt = 1; attempt <= 3; attempt += 1) {
    try {
      const response = await fetch(ALLOY.url)
      if (!response.ok) throw new Error(`${ALLOY.url} が ${String(response.status)} を返した`)
      const bytes = Buffer.from(await response.arrayBuffer())
      if (sha1Of(bytes) !== ALLOY.sha1) throw new Error(`${ALLOY.url} の SHA-1 が ${ALLOY.sha1} でない`)
      mkdirSync(ALLOY_CACHE, { recursive: true })
      writeFileSync(jar, bytes)
      return jar
    } catch (error) {
      lastError = error
    }
  }
  throw lastError
}

function sha1Of(bytes) {
  return createHash('sha1').update(bytes).digest('hex')
}

export function execModel(jar, model, out) {
  const run = spawnSync('java', ['-jar', jar, 'exec', '-q', '-f', '-c', '*', '-o', out, '-t', 'text', model], { encoding: 'utf8' })
  if (run.error) throw new Error(`java を起動できない (Alloy には Java 11 以上が要る): ${run.error.message}`)
  const receipt = join(out, 'receipt.json')
  if (!existsSync(receipt)) throw new Error(`Alloy が結果を書かなかった:\n${run.stdout}${run.stderr}`)
  return { run, receipt }
}

export function runModel(jar, model = MODEL) {
  const out = mkdtempSync(join(tmpdir(), 'approval-scope-'))
  try {
    const { run, receipt } = execModel(jar, model, out)
    const { commands } = JSON.parse(readFileSync(receipt, 'utf8'))
    const results = Object.fromEntries(Object.entries(commands).map(([name, command]) => [name, (command.solution ?? []).some((solution) => (solution.instances ?? []).length > 0)]))
    return { results, expectsMet: run.status === 0 }
  } finally {
    rmSync(out, { recursive: true, force: true })
  }
}

export function commandProblems(results) {
  const problems = []
  for (const [name, { found, means }] of Object.entries(EXPECTED)) {
    if (!(name in results)) problems.push(`モデルにコマンド ${name} が無い`)
    else if (results[name] !== found) {
      problems.push(found ? `${name}: 例が見つからなくなった (${means})。直したなら EXPECTED とモデルの expect を 0 にする` : `${name}: 例が見つかった (${means})。モデルかコードに新しい穴がある`)
    }
  }
  for (const name of Object.keys(results)) {
    if (!(name in EXPECTED)) problems.push(`コマンド ${name} が EXPECTED に無い`)
  }
  return problems
}

const BACKEND = 'backend/src/main/java/com/example/backend/servicedesk'

export const COVERED = [
  { file: `${BACKEND}/request/infrastructure/ApproverScope.java`, text: 'JOIN organizations ro ON ro.company_id = ao.company_id', assumes: '顧客の承認者は、報告者と同じ会社の組織にいるときだけ決められる (mayDecide)' },
  { file: `${BACKEND}/request/infrastructure/JdbcServiceRequests.java`, text: "'needed', LEAST(a.approvals_needed, (", assumes: '必要な承認の数は、決められる承認者の数で頭打ちになる (needed)' },
  { file: `${BACKEND}/request/domain/PendingApproval.java`, text: 'case APPROVED -> approvedBy.size() + 1 >= needed', assumes: '承認が決まるかは決裁のときにだけ調べる (approve)' },
  { file: `${BACKEND}/request/application/Approvals.java`, text: 'if (!reach.mayApprove(approver, key.itService()))', assumes: '決裁できるのは承認の権限がある人だけ (mayApprove)' },
  { file: `${BACKEND}/approver/application/ApproverRoster.java`, text: 'if (approval.approvers().size() - 1 < approval.needed())', assumes: '承認者の削除は、残りが必要な数を下回らないときだけ (removeApprover)' },
  { file: `${BACKEND}/approver/application/ApproverRoster.java`, text: 'if (!added.role().isStaff()', assumes: 'スタッフは報告者の会社にかかわらず承認者に足せる (addApprover)' },
  { file: `${BACKEND}/request/domain/PendingApproval.java`, text: 'return approvedBy.size() >= needed || stillToDecide().stream().noneMatch(mayApprove::contains);', assumes: '必要な数が集まったか、まだ決めていない人の誰も承認できない承認を、止まった承認として出す (shownAsStuck)' },
]

export function codeProblems(read) {
  return COVERED.filter(({ file, text }) => !read(file).includes(text)).map(
    ({ file, assumes }) => `${file} がモデルの前提 (${assumes}) から外れた: コードを戻すか、${MODEL} を直してから COVERED を更新する`,
  )
}

if (import.meta.main) {
  const { receipt } = execModel(await alloyJar(), MODEL, 'verification/alloy')
  console.log(receipt)
}
