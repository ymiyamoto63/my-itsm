import { describe, expect, it } from 'vitest'
import type { ServiceFile } from '../api'
import { newestFirst, nextSort, sortFiles } from '../file-table'

function file(change: Partial<ServiceFile>): ServiceFile {
  return {
    id: '00000000-0000-4000-8000-000000000000',
    title: '',
    kind: 'OTHER',
    fileName: '',
    contentType: 'text/plain',
    size: 1,
    previewable: true,
    audience: 'STAFF',
    customers: [],
    state: 'PUBLISHED',
    approvalRequest: null,
    uploader: null,
    uploadedAt: '2026-12-01T00:00:00Z',
    expiresAt: null,
    ...change,
  }
}

const titles = (files: ServiceFile[]) => files.map((each) => each.title)

describe('sortFiles', () => {
  const files = [
    file({ title: '手順 10', size: 30, uploadedAt: '2026-12-02T00:00:00Z' }),
    file({
      title: '手順 2',
      size: 5,
      uploadedAt: '2026-12-03T00:00:00Z',
      expiresAt: '2027-01-01T00:00:00Z',
    }),
    file({
      title: 'あ',
      size: 100,
      uploadedAt: '2026-12-01T00:00:00Z',
      expiresAt: '2026-12-31T00:00:00Z',
    }),
  ]

  it('puts the newest first by default', () => {
    expect(titles(sortFiles(files, newestFirst))).toEqual(['手順 2', '手順 10', 'あ'])
  })

  it('sorts text with numbers in natural order both ways', () => {
    expect(titles(sortFiles(files, { column: 'title', direction: 'ascending' }))).toEqual([
      'あ',
      '手順 2',
      '手順 10',
    ])
    expect(titles(sortFiles(files, { column: 'title', direction: 'descending' }))).toEqual([
      '手順 10',
      '手順 2',
      'あ',
    ])
  })

  it('sorts sizes as numbers and keeps files without an expiry last', () => {
    expect(titles(sortFiles(files, { column: 'size', direction: 'ascending' }))).toEqual([
      '手順 2',
      '手順 10',
      'あ',
    ])
    expect(titles(sortFiles(files, { column: 'expiresAt', direction: 'ascending' }))).toEqual([
      'あ',
      '手順 2',
      '手順 10',
    ])
    expect(titles(sortFiles(files, { column: 'expiresAt', direction: 'descending' }))).toEqual([
      '手順 2',
      'あ',
      '手順 10',
    ])
  })
})

describe('sortFiles by kind', () => {
  it('orders kinds as daily, monthly, manual, other', () => {
    const kinds = [
      file({ title: 'その他', kind: 'OTHER' }),
      file({ title: '手順', kind: 'MANUAL' }),
      file({ title: '日報', kind: 'DAILY_REPORT' }),
      file({ title: '月報', kind: 'MONTHLY_REPORT' }),
    ]
    expect(titles(sortFiles(kinds, { column: 'kind', direction: 'ascending' }))).toEqual([
      '日報',
      '月報',
      '手順',
      'その他',
    ])
  })
})

describe('nextSort', () => {
  it('starts a new column ascending and flips the same column', () => {
    expect(nextSort(newestFirst, 'title')).toEqual({ column: 'title', direction: 'ascending' })
    expect(nextSort({ column: 'title', direction: 'ascending' }, 'title')).toEqual({
      column: 'title',
      direction: 'descending',
    })
    expect(nextSort(newestFirst, 'uploadedAt')).toEqual({
      column: 'uploadedAt',
      direction: 'ascending',
    })
  })
})
