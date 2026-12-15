export const CANARY = 'DatabaseUserTest#theApplicationConnectsAsAUserThatOwnsNothing'

export const EXISTING_BEHAVIOR = /^R\d+-0-\d+$/

export function newRequirementTests(declarations, baseTestMethods) {
  return declarations.filter(
    ({ id, test }) => /^\w+#\w+$/.test(test) && !baseTestMethods.has(test) && !EXISTING_BEHAVIOR.test(id),
  )
}

export function surefireSelector(tests) {
  const methods = new Map()
  for (const test of [...tests.map(({ test }) => test), CANARY]) {
    const [className, method] = test.split('#')
    if (!methods.has(className)) methods.set(className, [])
    methods.get(className).push(method)
  }
  return [...methods].map(([className, list]) => `${className}#${list.join('+')}`).join(',')
}

export function failFirstOutcome(tests, { compiled, results }) {
  if (!compiled) {
    return {
      problems: [],
      lines: tests.map(({ id, test }) => `${id} ${test}: 落ちた (変更前のコードでは、テストがコンパイルできない)`),
    }
  }
  if (results.get(CANARY) !== 'passed') {
    return {
      problems: [
        `${CANARY} did not pass on the code before this change (${results.get(CANARY) ?? 'missing'}), so the application or its database did not start there and the new tests prove nothing; read the log of this step`,
      ],
      lines: [],
    }
  }
  const problems = []
  const lines = []
  for (const { id, test, where } of tests) {
    const status = results.get(test)
    if (status === 'failed') {
      lines.push(`${id} ${test}: 落ちた`)
    } else if (status === 'passed') {
      problems.push(
        `${where}: ${test} (${id}) passes on the code before this change, so it does not show the new behavior; make it check what the change adds`,
      )
    } else {
      problems.push(`${where}: ${test} (${id}) did not run on the code before this change (${status ?? 'missing'})`)
    }
  }
  return { problems, lines }
}

const plainName = (name) => name.replace(/[([{].*$/s, '').trim()
const simpleClassName = (className) => className.split('.').pop().split('$')[0]
const attribute = (tag, name) => new RegExp(`\\b${name}="([^"]*)"`).exec(tag)?.[1]
const unescapeXml = (text) =>
  text.replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&amp;/g, '&')

function worse(a, b) {
  const order = ['failed', 'skipped', 'passed']
  return order.indexOf(a) <= order.indexOf(b) ? a : b
}

function record(results, key, status) {
  results.set(key, results.has(key) ? worse(results.get(key), status) : status)
}

export function readSurefire(xml, results) {
  for (const match of xml.matchAll(/<testcase\b([^>]*?)(\/>|>([\s\S]*?)<\/testcase>)/g)) {
    const className = attribute(match[1], 'classname')
    const name = attribute(match[1], 'name')
    if (className === undefined || name === undefined) continue
    const body = match[3] ?? ''
    const status = /<(?:failure|error)\b/.test(body) ? 'failed' : /<skipped\b/.test(body) ? 'skipped' : 'passed'
    record(results, `${simpleClassName(className)}#${plainName(unescapeXml(name))}`, status)
  }
}

