export function checkScripts(names) {
  return names.filter((name) => /^check-.+\.mjs$/.test(name) && !name.endsWith('.test.mjs')).sort()
}

export function report(results) {
  const failed = results.filter((result) => result.status !== 0)
  const lines = failed.flatMap((result) => [
    `✗ ${result.script}`,
    ...result.output
      .split('\n')
      .filter((line) => line.trim() !== '')
      .map((line) => `  ${line}`),
  ])
  lines.push(`${results.length - failed.length}/${results.length} のチェックが通った`)
  return lines.join('\n')
}
