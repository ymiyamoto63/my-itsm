import { describe, expect, it } from 'vitest'
import {
  PORTAL_URL_LIMIT,
  canReadDocuments,
  canShareDocuments,
  documentLink,
  handlersOf,
  isPortalUrl,
  membersOf,
  portalUrlOf,
  type Department,
} from '../api'

const departments: Department[] = [
  {
    id: '00000000-0000-4000-8000-000000000001',
    name: 'システム管理部',
    administersSystem: true,
    portalUrl: null,
    members: [
      { id: 'admin', displayName: '管理 一郎', role: 'LEAD' },
      { id: 'helper', displayName: '回答 二郎', role: 'REGULAR' },
    ],
  },
  {
    id: '00000000-0000-4000-8000-000000000002',
    name: 'ネットワーク部',
    administersSystem: false,
    portalUrl: 'https://network-portal.example.com/',
    members: [
      { id: 'lead', displayName: '網 三郎', role: 'LEAD' },
      { id: 'contractor', displayName: '委託 四郎', role: 'CONTRACT' },
      { id: 'admin', displayName: '管理 一郎', role: 'REGULAR' },
    ],
  },
]
const network = '00000000-0000-4000-8000-000000000002'

describe('the staff of a service', () => {
  it('lists the members of its department for teams', () => {
    expect(membersOf(departments, network).map((person) => person.id)).toEqual([
      'contractor',
      'admin',
      'lead',
    ])
  })

  it('adds the admins to the members for who handles it', () => {
    expect(handlersOf(departments, network).map((person) => person.id)).toEqual([
      'contractor',
      'admin',
      'lead',
    ])
    expect(handlersOf(departments, null).map((person) => person.id)).toEqual(['admin'])
  })
})

describe('the portal URL of a department', () => {
  it('accepts web addresses and an empty field', () => {
    expect(isPortalUrl('')).toBe(true)
    expect(isPortalUrl('  ')).toBe(true)
    expect(isPortalUrl(' https://portal.example.com/a?b=1 ')).toBe(true)
    expect(isPortalUrl('http://intra.example.com')).toBe(true)
  })

  it('rejects addresses that do not open a web page', () => {
    expect(
      [
        'javascript:alert(1)',
        'ftp://files.example.com/',
        'portal.example.com',
        'https://user:secret@portal.example.com/',
        `https://portal.example.com/${'a'.repeat(PORTAL_URL_LIMIT)}`,
      ].filter(isPortalUrl),
    ).toEqual([])
  })

  it('sends a trimmed address, or nothing for an empty field', () => {
    expect(portalUrlOf('  https://portal.example.com/  ')).toBe('https://portal.example.com/')
    expect(portalUrlOf('   ')).toBeNull()
  })
})

describe('department documents', () => {
  function networkDepartment(): Department {
    const found = departments.find((each) => each.name === 'ネットワーク部')
    if (!found) throw new Error('no network department')
    return found
  }

  it('lets every member and admins read and all but contract members share', () => {
    const network = networkDepartment()
    expect(canReadDocuments(network, { id: 'contractor', role: 'AGENT' })).toBe(true)
    expect(canShareDocuments(network, { id: 'contractor', role: 'AGENT' })).toBe(false)
    expect(canShareDocuments(network, { id: 'lead', role: 'AGENT' })).toBe(true)
    expect(canReadDocuments(network, { id: 'helper', role: 'AGENT' })).toBe(false)
    expect(canShareDocuments(network, { id: 'helper', role: 'AGENT' })).toBe(false)
    expect(canReadDocuments(network, { id: 'outsider', role: 'ADMIN' })).toBe(true)
    expect(canShareDocuments(network, { id: 'outsider', role: 'ADMIN' })).toBe(true)
  })

  it('links the download of a document', () => {
    expect(documentLink('d1', 'f/1')).toBe('/api/departments/d1/documents/f%2F1')
  })
})
