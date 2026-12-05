export const RETIRED = [
  { pattern: /tenant|テナント/i, concept: 'テナント (フェーズ 31 で廃止。顧客企業は組織で表す)' },
  {
    pattern: /\bservice[\s_-]?account|ServiceAccount|サービスアカウント/i,
    concept: 'サービスアカウント (フェーズ 31 で廃止。顧客企業は組織で表す)',
  },
  { pattern: /OperatorOnly|運営者/, concept: '運営者 (フェーズ 31 で廃止。提供する会社は 1 つ)' },
  {
    pattern: /サービスプロジェクト|ヘルプデスク|プロジェクト(?!ー)/,
    concept: 'サービスの古い呼び名 (2026-12-05 に「サポート窓口」、さらに「サービス」に統一)',
  },
  {
    pattern: /service_?projects?|help_?desk|project_?(key|id|agents?|admin|settings?)\b|\/projects\b/i,
    concept: 'サービスの古い識別子 (2026-12-05 に support desk、さらに service に改名)',
  },
  {
    pattern: /サポート窓口/,
    concept: 'サービスの古い呼び名 (フェーズ 35 でサービスとまとめ、「サービス」に統一)',
  },
  {
    pattern: /support[\s_-]?desks?|supportdesk/i,
    concept: 'サービスの古い識別子 (フェーズ 35 で service に改名)',
  },
  { pattern: /依頼タイプ/, concept: 'リクエストタイプの別の呼び名 (2026-12-05 に「リクエストタイプ」に統一)' },
  { pattern: /依頼者/, concept: '報告者の別の呼び名 (2026-12-05 に「報告者」に統一)' },
  { pattern: /エージェント用フィールド/, concept: 'スタッフ用の項目の別の呼び名 (2026-12-05 に「スタッフ用の項目」に統一)' },
]

const HISTORY = [/^backend\/src\/main\/resources\/db\/migration\/V\d+__/, /^docs\/roadmap\.md$/, /^scripts\/retired-words(\.test)?\.mjs$/]

const MIGRATION_NAME = /V\d+__\w+\.sql/g

export const keepsHistory = (path) => HISTORY.some((pattern) => pattern.test(path))

export function retiredWordProblems(files) {
  return files
    .filter((file) => !keepsHistory(file.path))
    .flatMap((file) =>
      file.text.split('\n').flatMap((line, index) =>
        RETIRED.filter((word) => word.pattern.test(line.replace(MIGRATION_NAME, ''))).map(
          (word) => `${file.path}:${index + 1}: 廃止した ${word.concept} の語が残っている`,
        ),
      ),
    )
}
