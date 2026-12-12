export const REQUIRED_FROM_PHASE = 59
export const MAX_BEHAVIOR_LENGTH = 120

const ID = /^(?:R\d+-\d+-\d+|I\d+)$/
const JAVA_TEST_ANNOTATION = /@(?:Test|Property|Example|ParameterizedTest|RepeatedTest)\b/
const JAVA_ANNOTATION = String.raw`@[\w.]+(?:\s*\((?:"[^"]*"|[^()"])*\))?`
const JAVA_METHOD = new RegExp(
  String.raw`((?:\s*${JAVA_ANNOTATION})+)\s*(?:(?:public|protected|private|static|final)\s+)*void\s+(\w+)\s*\(`,
  'g',
)
const JAVA_REQUIREMENT = /@Requirement\s*\(\s*id\s*=\s*"([^"]*)"\s*(?:,\s*value\s*=\s*"([^"]*)"\s*)?\)/
const FILE_REQUIREMENT = /\btest\(\s*(['"`])((?:(?!\1).)+)\1\s*,\s*requirement\(\s*'([^']*)'\s*(?:,\s*'([^']*)'\s*)?,?\s*\)/gs
const SUREFIRE_CLASS = /^(?:Test\w*|\w*Tests?|\w*TestCase)$/
const DESIGN_HEADING = /^## フェーズ (\d+)-(\d+) の設計$/
const REQUIREMENT_LINE = /^- 要件: (.+)$/

export const isInvariant = (id) => id.startsWith('I')
export const declaresFileRequirements = (source) => /^import \{ requirement \} from '\.\/requirement(?:\.mjs)?'/m.test(source)

const classNameOf = (path) => path.split('/').pop().replace(/\.java$/, '')

export function javaTestMethods(source, path) {
  return [...source.matchAll(JAVA_METHOD)]
    .filter((match) => JAVA_TEST_ANNOTATION.test(match[1]))
    .map((match) => `${classNameOf(path)}#${match[2]}`)
}

export function javaRequirements(source, path) {
  const className = classNameOf(path)
  const declarations = []
  const problems = []
  for (const match of source.matchAll(JAVA_METHOD)) {
    const requirement = JAVA_REQUIREMENT.exec(match[1])
    if (requirement === null) continue
    if (!JAVA_TEST_ANNOTATION.test(match[1])) {
      problems.push(`${path}: ${match[2]} has @Requirement but is not a test; put it on a @Test or @Property method`)
      continue
    }
    declarations.push({ id: requirement[1], behavior: requirement[2] ?? null, test: `${className}#${match[2]}`, where: path })
  }
  const written = source.match(/@Requirement\b/g)?.length ?? 0
  if (written !== declarations.length + problems.length) {
    problems.push(`${path}: write each @Requirement as @Requirement(id = "<id>", value = "<one sentence>") or @Requirement(id = "<id>") on a test method`)
  }
  if (declarations.length > 0 && !SUREFIRE_CLASS.test(className)) {
    problems.push(`${path}: Maven runs only test classes named Test*, *Test, *Tests or *TestCase; rename ${className} so that its requirement tests run`)
  }
  return { declarations, problems }
}

export function fileRequirements(source, path) {
  if (!declaresFileRequirements(source)) return { declarations: [], problems: [] }
  const declarations = [...source.matchAll(FILE_REQUIREMENT)].map((match) => ({
    id: match[3],
    behavior: match[4] ?? null,
    test: `${path} > ${match[2]}`,
    where: path,
  }))
  const written = source.match(/\brequirement\(/g)?.length ?? 0
  const problems =
    written === declarations.length
      ? []
      : [`${path}: write each requirement as test('<title>', requirement('<id>', '<one sentence>'), ...) or test('<title>', requirement('<id>'), ...)`]
  if (/^scripts\/.+\//.test(path)) problems.push(`${path}: CI runs only scripts/*.test.mjs; move the test up to scripts/ so that its requirement tests run`)
  return { declarations, problems }
}

export function collectRequirements(declarations) {
  const problems = []
  const byId = new Map()
  for (const declaration of declarations) {
    if (!byId.has(declaration.id)) byId.set(declaration.id, [])
    byId.get(declaration.id).push(declaration)
  }
  const requirements = []
  for (const [id, list] of byId) {
    const where = `${id} (${[...new Set(list.map((declaration) => declaration.where))].join(', ')})`
    if (!ID.test(id)) problems.push(`${where}: name a behavior R<phase>-<unit>-<number>, such as R58-2-1, and an invariant I<number>, such as I1`)
    const sentences = list.filter((declaration) => declaration.behavior !== null)
    if (sentences.length !== 1) {
      problems.push(`${where}: write the sentence of the requirement on exactly one of its tests (found ${String(sentences.length)}); the other tests give only the id`)
    }
    const behavior = sentences[0]?.behavior ?? ''
    if (sentences.length > 0 && (behavior.trim() === '' || behavior.length > MAX_BEHAVIOR_LENGTH)) {
      problems.push(`${where}: write the behavior as one sentence of at most ${String(MAX_BEHAVIOR_LENGTH)} characters; the tests carry the details`)
    }
    requirements.push({ id, behavior, tests: list.map((declaration) => declaration.test) })
  }
  return { problems, requirements }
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
      problems.push(
        `docs/roadmap.md: the design of phase ${name} has no "- 要件: R${name}-1, ..." line; put the requirements on their acceptance tests and list the ids`,
      )
    }
    for (const id of unitIds) {
      if (!ids.has(id)) problems.push(`docs/roadmap.md: the design of phase ${name} lists ${id}, which no test declares`)
    }
  }
  return problems
}
