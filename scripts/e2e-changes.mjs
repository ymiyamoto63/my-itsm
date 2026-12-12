export const isScreenFile = (path) => path.startsWith('frontend/src/') && path.endsWith('.vue')
export const isE2eSpec = (path) => path.startsWith('frontend/e2e/') && path.endsWith('.spec.ts')

const kept = (changes) => changes.filter((change) => change.status !== 'D')

export const changedSpecs = (changes) => kept(changes).filter((change) => isE2eSpec(change.path)).map((change) => change.path)

export function e2eChangeProblems(changes) {
  const screens = kept(changes).filter((change) => isScreenFile(change.path))
  if (screens.length === 0 || changedSpecs(changes).length > 0) return []
  return [
    `画面 (${screens.map((change) => change.path).join(', ')}) を変えたのに E2E (frontend/e2e/*.spec.ts) が変わっていない。変えた振る舞いを確かめる E2E を足すか直し (requirement() を付ける)、node scripts/verify.mjs でその E2E を流してから push する`,
  ]
}
