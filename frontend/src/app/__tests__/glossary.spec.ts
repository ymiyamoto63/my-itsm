import { describe, expect, it } from 'vitest'
import { alertMessages } from '@/features/alerting/alert'
import { authMessages } from '@/features/platform/auth'
import { itServiceAdminMessages } from '@/features/platform/it-service-admin'
import { requestMessages } from '@/features/service-desk/request'
import { glossaryFor } from '../glossary'
import { glossaryCategoryIds } from '../glossary-messages'

const glossary = glossaryFor('')
const entries = glossary.flatMap((group) => group.terms)
const names = entries.flatMap((entry) => [entry.term, ...entry.aliases])

describe('glossary', () => {
  it('shows every business domain in order', () => {
    expect(glossary.map((group) => group.id)).toEqual([...glossaryCategoryIds])
  })

  it('defines each term once, with a definition', () => {
    const terms = entries.map((entry) => entry.term)

    expect(terms.filter((term, index) => terms.indexOf(term) !== index)).toEqual([])
    expect(names.filter((name, index) => names.indexOf(name) !== index)).toEqual([])
    expect(entries.filter((entry) => entry.definition === '').map((entry) => entry.term)).toEqual(
      [],
    )
  })

  it.each([
    ['role', authMessages.role],
    ['status category', requestMessages.request.category],
    ['work category', requestMessages.request.workCategory],
    ['alert status', alertMessages.alert.status],
    ['itService settings tab', itServiceAdminMessages.itServiceAdmin.sections],
  ])('explains every %s the screens show', (_, labels) => {
    expect(Object.values(labels).filter((label) => !names.includes(label))).toEqual([])
  })

  it('explains every item of the menu by its own name', () => {
    const menuTerms = [
      '自分の仕事',
      'キュー',
      '重大インシデント',
      '既知のエラー',
      'アラート',
      '当番',
      '変更の予定',
      '資産',
      'サービス',
      'ナレッジ',
      '返信のテンプレート',
      '依頼の統計',
      '作業時間',
      '組織',
      '承認',
      'ヘルプセンター',
      'お知らせ',
      '監査ログ',
      '機能仕様書',
    ]
    expect(menuTerms.filter((term) => !names.includes(term))).toEqual([])
  })

  it('narrows the glossary to the terms holding every searched word', () => {
    const found = glossaryFor('CSAT').flatMap((group) => group.terms.map((entry) => entry.term))

    expect(found).toEqual(['満足度'])
    expect(glossaryFor('まったく無関係な語')).toEqual([])
  })
})
