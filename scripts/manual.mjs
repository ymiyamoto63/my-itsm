export const MANUAL = 'frontend/src/app/manual-messages.ts'

const USAGE_FILES = [
  /^frontend\/src\/features\/[^/]+\/[^/]+\/routes\.ts$/,
  /^frontend\/src\/app\/router\.ts$/,
  /^frontend\/src\/app\/navigation\.ts$/,
]

const IMPORT_STATEMENT = /^import\b[^;'"]*?(?:from\s*)?['"][^'"]*['"];?[ \t]*\n?/gm

export function onlyImportsDiffer(before, after) {
  return before.replace(IMPORT_STATEMENT, '') === after.replace(IMPORT_STATEMENT, '')
}

export function completedSubphases(roadmap) {
  return [...roadmap.matchAll(/^\|\s*(\d+-\d+)\s*\|.*\|\s*完了[^|]*\|\s*$/gm)].map((match) => match[1])
}

export const isUsageFile = (file) => USAGE_FILES.some((pattern) => pattern.test(file))

export function manualProblems(changedFiles, roadmapBefore, roadmapAfter) {
  if (changedFiles.includes(MANUAL)) return []
  const before = new Set(completedSubphases(roadmapBefore))
  const reasons = [
    ...changedFiles
      .filter(isUsageFile)
      .map((file) => `${file} changes the pages or the menu`),
    ...completedSubphases(roadmapAfter)
      .filter((phase) => !before.has(phase))
      .map((phase) => `docs/roadmap.md completes ${phase}`),
  ]
  return reasons.map(
    (reason) =>
      `${reason}, but ${MANUAL} is unchanged: update the manual so that it explains what users can now do`,
  )
}
