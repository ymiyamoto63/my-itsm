export const MIGRATION_DIRECTORY = 'backend/src/main/resources/db/migration/'

const VERSIONED = /^V(\d+)__\w+\.sql$/

export function versionOf(path) {
  const match = VERSIONED.exec(path.slice(path.lastIndexOf('/') + 1))
  return match === null ? null : Number(match[1])
}

export function migrationProblems(applied, changes) {
  const problems = []
  const highest = Math.max(0, ...applied.map((path) => versionOf(path) ?? 0))
  const versions = new Map(applied.map((path) => [versionOf(path), path]))
  for (const { status, path } of changes) {
    if (applied.includes(path) && status !== 'A') {
      problems.push(`${path}: applied migrations cannot change; add a new migration instead`)
      continue
    }
    if (status !== 'A') continue
    const version = versionOf(path)
    if (version === null) {
      problems.push(`${path}: name a migration V<number>__<description>.sql`)
    } else if (versions.has(version)) {
      problems.push(`${path}: version ${version} is taken by ${versions.get(version)}`)
    } else if (version <= highest) {
      problems.push(`${path}: version ${version} must be higher than the applied V${highest}`)
    } else {
      versions.set(version, path)
    }
  }
  return problems
}
