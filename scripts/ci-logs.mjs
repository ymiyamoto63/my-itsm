const BYTE_ORDER_MARK = 0xfeff
const TIMESTAMP = /^\d{4}-\d\d-\d\dT[\d:.]+Z ?/
const NOISE = /^\s*(✓|ok \d+ )|^##\[(group|endgroup)\]|^\||Tests run: \d+, Failures: 0, Errors: 0/

export function repositoryOf(remoteUrl) {
  const match = /[/:]([\w.-]+)\/([\w.-]+?)(?:\.git)?\/?$/.exec(remoteUrl.trim())
  return match === null ? null : `${match[1]}/${match[2]}`
}

export function jobIdOf(detailsUrl) {
  const match = /\/actions\/runs\/\d+\/job\/(\d+)/.exec(detailsUrl ?? '')
  return match === null ? null : match[1]
}

function entriesOf(log) {
  const entries = []
  const text = log.charCodeAt(0) === BYTE_ORDER_MARK ? log.slice(1) : log
  for (const line of text.split('\n')) {
    if (TIMESTAMP.test(line) || entries.length === 0) entries.push(line.replace(TIMESTAMP, ''))
    else entries[entries.length - 1] += `\n${line}`
  }
  return entries
}

export function failureExcerpt(log, { before = 60, laterErrors = 20 } = {}) {
  const entries = entriesOf(log)
  const first = entries.findIndex((entry) => entry.startsWith('##[error]'))
  if (first === -1) return entries.filter((entry) => !NOISE.test(entry)).slice(-before).join('\n')
  const stepStart = entries.findLastIndex((entry, index) => index < first && entry.startsWith('##[group]Run '))
  const leadUp = entries.slice(Math.max(stepStart, 0), first).filter((entry) => !NOISE.test(entry))
  const errors = [...new Set(entries.slice(first).filter((entry) => entry.startsWith('##[error]')))].slice(0, laterErrors)
  return [...leadUp.slice(-before), ...errors].join('\n')
}

export function failuresToShow(runs, gate) {
  const failed = runs.filter((run) => run.conclusion === 'failure' || run.conclusion === 'timed_out')
  return failed.some((run) => run.name !== gate) ? failed.filter((run) => run.name !== gate) : failed
}
