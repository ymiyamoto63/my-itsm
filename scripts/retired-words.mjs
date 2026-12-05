export const RETIRED = [
  { pattern: /tenant|テナント/i, concept: 'テナント (フェーズ 31 で廃止。顧客企業は組織で表す)' },
  {
    pattern: /\bservice[\s_-]?account|ServiceAccount|サービスアカウント/i,
    concept: 'サービスアカウント (フェーズ 31 で廃止。顧客企業は組織で表す)',
  },
  { pattern: /OperatorOnly|運営者/, concept: '運営者 (フェーズ 31 で廃止。提供する会社は 1 つ)' },
  {
    pattern: /サービスプロジェクト|ヘルプデスク|プロジェクト(?!ー)/,
    concept: 'サポート窓口の古い呼び名 (2026-12-05 に「サポート窓口」に統一)',
  },
  {
    pattern: /service_?projects?|help_?desk|project_?(key|id|agents?|admin|settings?)\b|\/projects\b/i,
    concept: 'サポート窓口の古い識別子 (2026-12-05 に support desk に改名)',
  },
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
