import { describe, expect, it } from 'vitest'
import {
  addDrafts,
  kindOf,
  MAX_FILE_BYTES,
  MAX_FILES_AT_ONCE,
  readyToSend,
  titleOf,
} from '../file-drafts'

function counter() {
  let next = 0
  return () => next++
}

const fileOf = (name: string, size: number) => new File([new Uint8Array(size)], name)

describe('file drafts', () => {
  it('titles each file by its name without the extension', () => {
    expect(titleOf('手順書.v2.pdf')).toBe('手順書.v2')
    expect(titleOf('README')).toBe('README')
    expect(titleOf('.env')).toBe('.env')
  })

  it('guesses the kind from the file name and falls back to other', () => {
    expect(kindOf('2026-12-12 日報.xlsx')).toBe('DAILY_REPORT')
    expect(kindOf('monthly-report-11.pdf')).toBe('MONTHLY_REPORT')
    expect(kindOf('VPN 手順書.pdf')).toBe('MANUAL')
    expect(kindOf('ledger.csv')).toBe('OTHER')
  })

  it('marks empty and too large files and keeps at most the limit at once', () => {
    const { drafts } = addDrafts(
      [],
      [
        fileOf('a.txt', 1),
        fileOf('b.txt', 0),
        fileOf('c.txt', MAX_FILE_BYTES + 1),
        fileOf('d.txt', MAX_FILE_BYTES),
      ],
      counter(),
    )
    expect(drafts.map((draft) => [draft.key, draft.title, draft.problem])).toEqual([
      [0, 'a', undefined],
      [1, 'b', 'empty'],
      [2, 'c', 'tooLarge'],
      [3, 'd', undefined],
    ])

    const many = Array.from({ length: MAX_FILES_AT_ONCE + 1 }, (_, index) =>
      fileOf(`${String(index)}.txt`, 1),
    )
    const full = addDrafts([], many, counter())
    expect(full.drafts).toHaveLength(MAX_FILES_AT_ONCE)
    expect(full.overflow).toBe(true)
    expect(addDrafts([], many.slice(0, MAX_FILES_AT_ONCE), counter()).overflow).toBe(false)
  })

  it('is ready only when every file fits and has a title', () => {
    const { drafts } = addDrafts([], [fileOf('a.txt', 1), fileOf('b.txt', 1)], counter())
    expect(readyToSend(drafts)).toBe(true)
    expect(readyToSend([])).toBe(false)
    expect(readyToSend(drafts.map((draft) => ({ ...draft, title: ' ' })))).toBe(false)
    expect(readyToSend(addDrafts([], [fileOf('e.txt', 0)], counter()).drafts)).toBe(false)
  })
})
