import { describe, expect, it } from 'vitest'
import { insertMention, mentionCandidates, mentionedIds, mentionQuery } from '../mentions'

const hanako = { id: 'a', displayName: 'エージェント 花子' }
const taro = { id: 'b', displayName: '管理 太郎' }

describe('mentions', () => {
  it('finds the name being typed after an @ at the start of a word', () => {
    expect(mentionQuery('@')).toBe('')
    expect(mentionQuery('確認を @エー')).toBe('エー')
    expect(mentionQuery('行1\n@管')).toBe('管')
    expect(mentionQuery('mail@example')).toBeNull()
    expect(mentionQuery('@花子 さん')).toBeNull()
    expect(mentionQuery('なし')).toBeNull()
  })

  it('offers the staff whose name contains the typed text', () => {
    expect(mentionCandidates([hanako, taro], '')).toEqual([hanako, taro])
    expect(mentionCandidates([hanako, taro], '太郎')).toEqual([taro])
    expect(mentionCandidates([{ id: 'c', displayName: 'Alice' }], 'ali')).toHaveLength(1)
    expect(mentionCandidates([hanako, taro], '', 1)).toEqual([hanako])
  })

  it('replaces the typed text with the chosen name and moves the caret after it', () => {
    expect(insertMention('見て @管 ください', 5, taro)).toEqual({
      body: '見て @管理 太郎  ください',
      caret: 10,
    })
    expect(insertMention('@', 1, hanako)).toEqual({ body: '@エージェント 花子 ', caret: 11 })
  })

  it('keeps only the people whose mention is still in the text', () => {
    expect(mentionedIds('@管理 太郎 と @管理 太郎', [taro, hanako, taro])).toEqual(['b'])
    expect(mentionedIds('消した', [taro])).toEqual([])
  })
})
