export const REQUIREMENTS_DIRECTORY = 'spec/requirements'
export const REQUIRED_FROM_PHASE = 59
export const MAX_BEHAVIOR_LENGTH = 120

const ID = /^R(\d+)-(\d+)-(\d+)$/
const JAVA_TEST = /^([A-Z][A-Za-z0-9]*)#([a-z][A-Za-z0-9]*)$/
const FILE_TEST = /^(frontend\/\S+\.(?:spec|test)\.ts) > (.+)$/
const DESIGN_HEADING = /^## フェーズ (\d+)-(\d+) の設計$/
const REQUIREMENT_LINE = /^- 要件: (.+)$/

export function parseTest(reference) {
  const java = JAVA_TEST.exec(reference)
  if (java) return { kind: 'java', className: java[1], method: java[2] }
  const file = FILE_TEST.exec(reference)
  if (file) return { kind: 'file', path: file[1], title: file[2] }
  return null
}

export function requirementProblems(files, testExists) {
  const problems = []
  const ids = new Map()
  for (const [path, text] of Object.entries(files)) {
    let parsed
    try {
      parsed = JSON.parse(text)
    } catch (error) {
      problems.push(`${path}: not valid JSON (${error.message})`)
      continue
    }
    for (const requirement of parsed.requirements ?? []) {
      const where = `${path}: ${requirement.id ?? '(no id)'}`
      if (!ID.test(requirement.id ?? '')) problems.push(`${where}: name it R<phase>-<unit>-<number>, such as R58-2-1`)
      if (ids.has(requirement.id)) problems.push(`${where}: the id is also used in ${ids.get(requirement.id)}`)
      ids.set(requirement.id, path)
      const behavior = requirement.behavior ?? ''
      if (behavior.trim() === '' || behavior.includes('\n') || behavior.length > MAX_BEHAVIOR_LENGTH) {
        problems.push(`${where}: write the behavior as one sentence of at most ${MAX_BEHAVIOR_LENGTH} characters; the tests carry the details`)
      }
      if (!Array.isArray(requirement.tests) || requirement.tests.length === 0) {
        problems.push(`${where}: list the acceptance tests that show the behavior`)
        continue
      }
      for (const reference of requirement.tests) {
        const test = parseTest(reference)
        if (test === null) {
          problems.push(`${where}: "${reference}" is not <TestClass>#<method> or frontend/<path>.spec.ts > <test title>`)
        } else if (!testExists(test)) {
          problems.push(`${where}: the test "${reference}" does not exist; write it (failing) before the code, or fix the reference`)
        }
      }
    }
  }
  return { problems, ids: new Set(ids.keys()) }
}

export function roadmapRequirementProblems(roadmap, ids) {
  const problems = []
  let unit = null
  const listed = new Map()
  for (const line of roadmap.split('\n')) {
    const heading = DESIGN_HEADING.exec(line)
    if (heading) {
      unit = { phase: Number(heading[1]), name: `${heading[1]}-${heading[2]}` }
      listed.set(unit.name, { phase: unit.phase, ids: [] })
      continue
    }
    if (line.startsWith('## ')) unit = null
    const requirements = REQUIREMENT_LINE.exec(line)
    if (unit && requirements) listed.get(unit.name).ids.push(...requirements[1].split(/[、,]\s*/).map((id) => id.trim()))
  }
  for (const [name, { phase, ids: unitIds }] of listed) {
    if (phase >= REQUIRED_FROM_PHASE && unitIds.length === 0) {
      problems.push(`docs/roadmap.md: the design of phase ${name} has no "- 要件: R${name}-1, ..." line; add the requirements to ${REQUIREMENTS_DIRECTORY}/<group>.json with their acceptance tests`)
    }
    for (const id of unitIds) {
      if (!ids.has(id)) problems.push(`docs/roadmap.md: the design of phase ${name} lists ${id}, which is not in ${REQUIREMENTS_DIRECTORY}/`)
    }
  }
  return problems
}
