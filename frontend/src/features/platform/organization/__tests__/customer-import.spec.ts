import { describe, expect, it } from 'vitest'
import { csvTemplate, decodeCsv } from '@/shared/csv/csv'
import { customerImportColumns, readCustomerImport } from '../customer-import'

describe('readCustomerImport', () => {
  it('maps the columns by their header and keeps the line numbers of the file', () => {
    const parsed = readCustomerImport(
      '名前,メールアドレス,組織,顧客企業,メモ\n 山田 , yamada@example.com ,東京,A 社,x\n\n,,,B 社,',
    )

    expect(parsed.missingColumns).toEqual([])
    expect(parsed.lines).toEqual([2, 4])
    expect(parsed.rows).toEqual([
      { company: 'A 社', organization: '東京', email: 'yamada@example.com', name: '山田' },
      { company: 'B 社', organization: '', email: '', name: '' },
    ])
  })

  it('needs only the company column', () => {
    expect(readCustomerImport('顧客企業\nA 社').missingColumns).toEqual([])
    expect(readCustomerImport('組織\n東京').missingColumns).toEqual(['顧客企業'])
  })

  it('reads its own template as a header without rows', () => {
    const parsed = readCustomerImport(
      decodeCsv(new TextEncoder().encode(csvTemplate(customerImportColumns))),
    )
    expect(parsed.missingColumns).toEqual([])
    expect(parsed.rows).toEqual([])
  })
})
