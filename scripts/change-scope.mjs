const CODE_DIRECTORIES = ['backend/', 'frontend/']

export const isDocumentationOnly = (changedPaths) =>
  changedPaths.length > 0 &&
  changedPaths.every((path) => path.endsWith('.md') && !CODE_DIRECTORIES.some((directory) => path.startsWith(directory)))

export function changeScope({ event, changedPaths }) {
  if (event === 'workflow_dispatch') return { code: true, reason: 'started by hand' }
  if (isDocumentationOnly(changedPaths())) return { code: false, reason: 'only Markdown documents outside the backend and frontend changed' }
  return { code: true, reason: 'code or other files changed' }
}
