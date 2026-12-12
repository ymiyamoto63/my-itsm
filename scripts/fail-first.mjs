export const CANARY = 'DatabaseUserTest#theApplicationConnectsAsAUserThatOwnsNothing'

export function newRequirementTests(declarations, baseTestMethods) {
  return declarations.filter(({ test }) => /^\w+#\w+$/.test(test) && !baseTestMethods.has(test))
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
