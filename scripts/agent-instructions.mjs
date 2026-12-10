export const IMPORT_LINE = '@AGENTS.md'

export function agentInstructionsProblems({ agents, claude }) {
  const problems = []
  if (agents === null || agents.trim() === '') problems.push('AGENTS.md がない (開発のルールは複数の AI のコーディングエージェントが読む AGENTS.md に置く)')
  if (claude !== null && claude.trim() !== IMPORT_LINE) {
    problems.push(`CLAUDE.md は ${IMPORT_LINE} の 1 行だけにする (ルールは AGENTS.md に書く。CLAUDE.md に書くとほかのツールから見えない)`)
  }
  return problems
}
