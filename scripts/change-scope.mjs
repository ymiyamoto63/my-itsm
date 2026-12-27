const CODE_DIRECTORIES = ['backend/', 'frontend/']

export const isDocumentationOnly = (changedPaths) =>
  changedPaths.length > 0 &&
  changedPaths.every((path) => path.endsWith('.md') && !CODE_DIRECTORIES.some((directory) => path.startsWith(directory)))

const isFrontendSource = (path) => path.startsWith('frontend/src/') && /(?<!\.spec)\.(ts|vue)$/.test(path)

export function changeScope({ event, changedPaths }) {
  if (event === 'workflow_dispatch') return { code: true, browserCoverage: true, reason: 'started by hand' }
  const paths = changedPaths()
  if (isDocumentationOnly(paths)) return { code: false, browserCoverage: false, reason: 'only Markdown documents outside the backend and frontend changed' }
  return { code: true, browserCoverage: paths.some(isFrontendSource), reason: 'code or other files changed' }
}
