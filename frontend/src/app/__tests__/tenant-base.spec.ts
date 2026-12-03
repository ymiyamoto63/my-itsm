import { describe, expect, it } from 'vitest'
import { tenantBase, applyTenantBase } from '../tenant-base'

describe('tenantBase', () => {
  it('keeps the tenant at the start of the path', () => {
    expect(tenantBase('/t/acme/queue/IT-1')).toBe('/t/acme/')
    expect(tenantBase('/t/a/')).toBe('/t/a/')
  })

  it('is the root when the path names no tenant', () => {
    expect(tenantBase('/queue')).toBe('/')
    expect(tenantBase('/t/acme')).toBe('/')
    expect(tenantBase('/t/ACME/queue')).toBe('/')
    expect(tenantBase('/t/-acme/queue')).toBe('/')
    expect(tenantBase('/x/t/acme/queue')).toBe('/')
  })
})

describe('applyTenantBase', () => {
  it('makes relative addresses of the page start at the tenant', () => {
    const page = document.implementation.createHTMLDocument()

    expect(applyTenantBase(page, '/t/acme/portal')).toBe('/t/acme/')
    expect(page.head.querySelector('base')?.getAttribute('href')).toBe('/t/acme/')
  })
})
