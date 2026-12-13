import assert from 'node:assert/strict'
import { test } from 'node:test'
import { retiredWordProblems } from './retired-words.mjs'

test('reports the retired concepts where people or API clients would see them', () => {
  assert.deepEqual(
    retiredWordProblems([
      { path: 'backend/src/main/java/A.java', text: 'class A {}\nCurrentTenant tenant;' },
      { path: 'frontend/src/b.ts', text: "const label = 'サービスアカウント'\nconst id = serviceAccountId" },
      { path: 'backend/src/main/java/E.java', text: '@OperatorOnly' },
      { path: 'backend/src/test/java/C.java', text: 'private UserDetailsService accounts;' },
      { path: 'backend/src/main/java/D.java', text: 'ProjectKey key;\nget("/api/projects/IT")\nservice_projects\nhelpDesk' },
      { path: 'frontend/src/c.ts', text: "nav: 'プロジェクト'\nlabel: '受け付けるヘルプデスク'\nsummary: '会議室のプロジェクター'" },
      { path: 'frontend/src/d.ts', text: "title: 'サポート窓口'\nuseSupportDesks()\nsupport_desk_id\n/api/support-desks\nplatform.supportdesk\nservice: 'サービス'" },
      { path: 'docs/db/platform.md', text: '### 依頼タイプ (`request_types`)\n報告者' },
      { path: 'frontend/src/e.ts', text: "placeholder: '依頼者への返信'\ntitle: 'エージェント用フィールド'" },
      { path: 'frontend/src/f.ts', text: "term: '公開返信'\nsummary: '開き直した依頼'\ntitle: 'ナレッジベース'\nmine: '自分の問い合わせ'\norganization: '組織の問い合わせ'\nlabel: 'このシステムへの問い合わせ'\nsubmit: 'サインイン'\ntitle: 'タスクのひな形'\nterm: 'SLA 違反'\nnav: 'マイリクエスト'" },
    ]),
    [
      'backend/src/main/java/A.java:2: 廃止した テナント (フェーズ 31 で廃止。顧客企業は組織で表す) の語が残っている',
      'frontend/src/b.ts:1: 廃止した サービスアカウント (フェーズ 31 で廃止。顧客企業は組織で表す) の語が残っている',
      'frontend/src/b.ts:2: 廃止した サービスアカウント (フェーズ 31 で廃止。顧客企業は組織で表す) の語が残っている',
      'backend/src/main/java/E.java:1: 廃止した 運営者 (フェーズ 31 で廃止。提供する会社は 1 つ) の語が残っている',
      'backend/src/main/java/D.java:1: 廃止した サービスの古い識別子 (2026-12-05 に support desk、さらに service に改名) の語が残っている',
      'backend/src/main/java/D.java:2: 廃止した サービスの古い識別子 (2026-12-05 に support desk、さらに service に改名) の語が残っている',
      'backend/src/main/java/D.java:3: 廃止した サービスの古い識別子 (2026-12-05 に support desk、さらに service に改名) の語が残っている',
      'backend/src/main/java/D.java:4: 廃止した サービスの古い識別子 (2026-12-05 に support desk、さらに service に改名) の語が残っている',
      'frontend/src/c.ts:1: 廃止した サービスの古い呼び名 (2026-12-05 に「サポート窓口」、さらに「サービス」に統一) の語が残っている',
      'frontend/src/c.ts:2: 廃止した サービスの古い呼び名 (2026-12-05 に「サポート窓口」、さらに「サービス」に統一) の語が残っている',
      'frontend/src/d.ts:1: 廃止した サービスの古い呼び名 (フェーズ 35 でサービスとまとめ、「サービス」に統一) の語が残っている',
      'frontend/src/d.ts:2: 廃止した サービスの古い識別子 (フェーズ 35 で service に改名) の語が残っている',
      'frontend/src/d.ts:3: 廃止した サービスの古い識別子 (フェーズ 35 で service に改名) の語が残っている',
      'frontend/src/d.ts:4: 廃止した サービスの古い識別子 (フェーズ 35 で service に改名) の語が残っている',
      'frontend/src/d.ts:5: 廃止した サービスの古い識別子 (フェーズ 35 で service に改名) の語が残っている',
      'docs/db/platform.md:1: 廃止した リクエストタイプの別の呼び名 (2026-12-05 に「リクエストタイプ」に統一) の語が残っている',
      'frontend/src/e.ts:1: 廃止した 報告者の別の呼び名 (2026-12-05 に「報告者」に統一) の語が残っている',
      'frontend/src/e.ts:2: 廃止した スタッフ用の項目の別の呼び名 (2026-12-05 に「スタッフ用の項目」に統一) の語が残っている',
      'frontend/src/f.ts:1: 廃止した 公開の返信の別の呼び名 (2026-12-05 に「公開の返信」に統一) の語が残っている',
      'frontend/src/f.ts:2: 廃止した 再オープンの別の呼び名 (2026-12-05 に画面と同じ「再オープン」に統一) の語が残っている',
      'frontend/src/f.ts:3: 廃止した ナレッジの別の呼び名 (2026-12-05 にメニューと同じ「ナレッジ」に統一) の語が残っている',
      'frontend/src/f.ts:4: 廃止した 依頼の別の呼び名 (2026-12-05 にポータルのタブを「自分の依頼」「組織の依頼」に統一) の語が残っている',
      'frontend/src/f.ts:5: 廃止した 依頼の別の呼び名 (2026-12-05 にポータルのタブを「自分の依頼」「組織の依頼」に統一) の語が残っている',
      'frontend/src/f.ts:7: 廃止した ログインの別の呼び名 (2026-12-05 にログインの画面と同じ「ログイン」に統一) の語が残っている',
      'frontend/src/f.ts:8: 廃止した テンプレートの別の呼び名 (2026-12-05 に返信のテンプレートと同じ「テンプレート」に統一) の語が残っている',
      'frontend/src/f.ts:9: 廃止した SLA の超過の別の呼び名 (2026-12-05 に画面と同じ「超過」に統一) の語が残っている',
      'frontend/src/f.ts:10: 廃止した 依頼の状況の古い呼び名 (2026-12-05 にお客様のメニューを「依頼の状況」に統一) の語が残っている',
    ],
  )
})

test('leaves the applied migrations, the design notes and the tests alone', () => {
  assert.deepEqual(
    retiredWordProblems([
      { path: 'backend/src/main/resources/db/migration/V71__add_tenants.sql', text: 'CREATE TABLE tenants ();' },
      { path: 'docs/roadmap.md', text: 'フェーズ 26: テナント' },
      { path: 'docs/decisions.md', text: 'サポート窓口をサービスにまとめた' },
      { path: 'AGENTS.md', text: 'クローズした依頼' },
      { path: 'backend/src/test/java/A.java', text: 'void closesTenant() {}' },
      { path: 'frontend/e2e/a.spec.ts', text: "test('プロジェクト')" },
      { path: 'docs/db/platform.md', text: '作成したマイグレーション: `V76__add_tenant_name_and_logo.sql`' },
      { path: 'backend/src/main/resources/db/dev/R__dev_tenants.sql', text: 'INSERT INTO tenants;' },
      { path: 'docs/openapi.json', text: '"/api/projects": {}' },
    ]),
    [
      'backend/src/main/resources/db/dev/R__dev_tenants.sql:1: 廃止した テナント (フェーズ 31 で廃止。顧客企業は組織で表す) の語が残っている',
      'docs/openapi.json:1: 廃止した サービスの古い識別子 (2026-12-05 に support desk、さらに service に改名) の語が残っている',
    ],
  )
})

test('reports the retired names of signing out and of delete buttons, but not prose that says to erase something', () => {
  assert.deepEqual(
    retiredWordProblems([
      {
        path: 'frontend/src/g.ts',
        text: "body: 'サインアウトしたときに消えます。'\nremove: '交代を消す'\nhint: '不要なログを消すか、ディスクを広げてください'\nreason: 'ログインに成功した後に、失敗を消す'\nremove: '交代を削除'",
      },
    ]),
    [
      'frontend/src/g.ts:1: 廃止した ログアウトの別の呼び名 (総点検 2026-12-10 にメニューと同じ「ログアウト」に統一) の語が残っている',
      'frontend/src/g.ts:2: 廃止した 削除のボタンの別の呼び名 (総点検 2026-12-10 にほかのボタンと同じ「〜を削除」に統一) の語が残っている',
    ],
  )
})
