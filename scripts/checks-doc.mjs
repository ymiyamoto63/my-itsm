export const CHECKS_DATA = 'scripts/checks.json'
export const CHECKS_DOC = 'docs/checks.md'
export const WRITE_COMMAND = 'node scripts/check-checks-doc.mjs --write'

export function renderChecksDoc(checks) {
  return [
    '# リポジトリ全体のチェック',
    '',
    `この文書は \`${CHECKS_DATA}\` から \`${WRITE_COMMAND}\` で作る。説明を直すときは \`${CHECKS_DATA}\` を直す。`,
    '',
    ...checks.map((check) => `- **${check.title}** (${check.runs}): ${check.about}`),
    '',
  ].join('\n')
}

export function checksDataProblems(checks, checkScripts, exists) {
  const problems = []
  const listed = new Set(checks.map((check) => check.path))
  for (const script of checkScripts) {
    if (!listed.has(`scripts/${script}`)) {
      problems.push(`scripts/${script} is not in ${CHECKS_DATA}: add its title, how it runs and what it checks`)
    }
  }
  for (const check of checks) {
    if (!exists(check.path)) problems.push(`${CHECKS_DATA} lists ${check.path}, which does not exist: remove it`)
    for (const field of ['title', 'runs', 'about']) {
      if (typeof check[field] !== 'string' || check[field].trim() === '') {
        problems.push(`${CHECKS_DATA}: ${check.path} has no ${field}`)
      }
    }
  }
  return problems
}
