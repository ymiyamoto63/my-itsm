const TENANT_PATH = /^\/t\/([a-z0-9](?:[a-z0-9-]{0,30}[a-z0-9])?)\//

export function tenantBase(pathname: string): string {
  const match = TENANT_PATH.exec(pathname)
  return match === null ? '/' : `/t/${match[1] ?? ''}/`
}

export function applyTenantBase(document: Document, pathname: string): string {
  const base = tenantBase(pathname)
  const element = document.createElement('base')
  element.href = base
  document.head.prepend(element)
  return base
}
