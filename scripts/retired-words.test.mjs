import assert from 'node:assert/strict'
import { test } from 'node:test'
import { retiredWordProblems } from './retired-words.mjs'

test('reports the retired concepts wherever the code or the docs still name them', () => {
  assert.deepEqual(
    retiredWordProblems([
      { path: 'backend/src/main/java/A.java', text: 'class A {}\nCurrentTenant tenant;' },
      { path: 'frontend/src/b.ts', text: "const label = 'サービスアカウント'\nconst id = serviceAccountId" },
      { path: 'docs/architecture.md', text: '`@OperatorOnly` で宣言する' },
      { path: 'backend/src/test/java/C.java', text: 'private UserDetailsService accounts;' },
      { path: 'backend/src/main/java/D.java', text: 'ProjectKey key;\nget("/api/projects/IT")\nservice_projects\nhelpDesk' },
      { path: 'frontend/src/c.ts', text: "nav: 'プロジェクト'\nlabel: '受け付けるヘルプデスク'\nsummary: '会議室のプロジェクター'" },
    ]),
    [
      'backend/src/main/java/A.java:2: 廃止した テナント (フェーズ 31 で廃止。顧客企業は組織で表す) の語が残っている',
      'frontend/src/b.ts:1: 廃止した サービスアカウント (フェーズ 31 で廃止。顧客企業は組織で表す) の語が残っている',
      'frontend/src/b.ts:2: 廃止した サービスアカウント (フェーズ 31 で廃止。顧客企業は組織で表す) の語が残っている',
      'docs/architecture.md:1: 廃止した 運営者 (フェーズ 31 で廃止。提供する会社は 1 つ) の語が残っている',
      'backend/src/main/java/D.java:1: 廃止した サポート窓口の古い識別子 (2026-12-05 に support desk に改名) の語が残っている',
      'backend/src/main/java/D.java:2: 廃止した サポート窓口の古い識別子 (2026-12-05 に support desk に改名) の語が残っている',
      'backend/src/main/java/D.java:3: 廃止した サポート窓口の古い識別子 (2026-12-05 に support desk に改名) の語が残っている',
      'backend/src/main/java/D.java:4: 廃止した サポート窓口の古い識別子 (2026-12-05 に support desk に改名) の語が残っている',
      'frontend/src/c.ts:1: 廃止した サポート窓口の古い呼び名 (2026-12-05 に「サポート窓口」に統一) の語が残っている',
      'frontend/src/c.ts:2: 廃止した サポート窓口の古い呼び名 (2026-12-05 に「サポート窓口」に統一) の語が残っている',
    ],
  )
})

test('leaves the applied migrations, their names and the roadmap history alone', () => {
  assert.deepEqual(
    retiredWordProblems([
      { path: 'backend/src/main/resources/db/migration/V71__add_tenants.sql', text: 'CREATE TABLE tenants ();' },
      { path: 'docs/roadmap.md', text: 'フェーズ 26: テナント' },
      { path: 'docs/db/platform.md', text: '作成したマイグレーション: `V76__add_tenant_name_and_logo.sql`' },
      { path: 'backend/src/main/resources/db/dev/R__dev_tenants.sql', text: 'INSERT INTO tenants;' },
    ]),
    ['backend/src/main/resources/db/dev/R__dev_tenants.sql:1: 廃止した テナント (フェーズ 31 で廃止。顧客企業は組織で表す) の語が残っている'],
  )
})
