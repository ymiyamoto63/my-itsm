export function alertsOf(sarif) {
  return sarif.runs.flatMap((run) =>
    (run.results ?? []).map((result) => {
      const location = result.locations?.[0]?.physicalLocation
      const where = location ? `${location.artifactLocation?.uri}:${location.region?.startLine ?? 0}` : '(場所なし)'
      return `${where} ${result.ruleId}: ${result.message?.text ?? ''}`
    }),
  )
}
