export const IMPORT_LINE = '@AGENTS.md'
export const MAX_BYTES = 3072

export function agentInstructionsProblems({ agents, claude }) {
  const problems = []
  if (agents === null || agents.trim() === '') problems.push('AGENTS.md がない (開発のルールは複数の AI のコーディングエージェントが読む AGENTS.md に置く)')
  const bytes = agents === null ? 0 : Buffer.byteLength(agents)
  if (bytes > MAX_BYTES) {
    problems.push(
      `AGENTS.md is ${bytes} bytes, over the limit of ${MAX_BYTES}: move each rule that a check can enforce into that check (with how to fix it in the failure message) and delete it here`,
    )
  }
  if (claude !== null && claude.trim() !== IMPORT_LINE) {
    problems.push(`CLAUDE.md は ${IMPORT_LINE} の 1 行だけにする (ルールは AGENTS.md に書く。CLAUDE.md に書くとほかのツールから見えない)`)
  }
  return problems
}
