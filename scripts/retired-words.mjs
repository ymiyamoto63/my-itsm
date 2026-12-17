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
  { pattern: /公開返信/, concept: '公開の返信の別の呼び名 (2026-12-05 に「公開の返信」に統一)' },
  { pattern: /開き直/, concept: '再オープンの別の呼び名 (2026-12-05 に画面と同じ「再オープン」に統一)' },
  { pattern: /ナレッジベース/, concept: 'ナレッジの別の呼び名 (2026-12-05 にメニューと同じ「ナレッジ」に統一)' },
  { pattern: /サインイン/, concept: 'ログインの別の呼び名 (2026-12-05 にログインの画面と同じ「ログイン」に統一)' },
  { pattern: /サインアウト/, concept: 'ログアウトの別の呼び名 (総点検 2026-12-10 にメニューと同じ「ログアウト」に統一)' },
  { pattern: /['"`][^'"`、。]{0,20}を消す['"`]/, concept: '削除のボタンの別の呼び名 (総点検 2026-12-10 にほかのボタンと同じ「〜を削除」に統一)' },
  { pattern: /ひな形/, concept: 'テンプレートの別の呼び名 (2026-12-05 に返信のテンプレートと同じ「テンプレート」に統一)' },
  { pattern: /SLA (の)?違反/, concept: 'SLA の超過の別の呼び名 (2026-12-05 に画面と同じ「超過」に統一)' },
  { pattern: /マイリクエスト/, concept: '依頼の状況の古い呼び名 (2026-12-05 にお客様のメニューを「依頼の状況」に統一)' },
  { pattern: /要約(?!し|す)/, concept: '件名の古い呼び名 (フェーズ 49 で、お客様にも分かる「件名」に統一)' },
  { pattern: /クローズ/, concept: '解決済み・完了の別の呼び名 (フェーズ 49 で、アラートも依頼と同じ「解決済み」に統一)' },
  { pattern: /メールの共有先/, concept: 'メールだけの関係者の古い呼び名 (フェーズ 65-3 で参加者とまとめて「関係者」にした)' },
  { pattern: /顧客のレポート|顧客別のレポート/, concept: '顧客ごとの実績の古い呼び名 (フェーズ 64-4 で配布ファイルの種別のレポートと分けた)' },
  { pattern: /主管部の資料|department_?documents?/i, concept: '主管部の資料 (フェーズ 64-3 で廃止。配布ファイルにまとめた)' },
  { pattern: /(自分|組織)の問い合わせ/, concept: '依頼の別の呼び名 (2026-12-05 にポータルのタブを「自分の依頼」「組織の依頼」に統一)' },
]

const HISTORY = [/^backend\/src\/main\/resources\/db\/migration\/V\d+__/, /^scripts\/retired-words(\.test)?\.mjs$/]

const MIGRATION_NAME = /V\d+__\w+\.sql/g

const SHOWN = [/^frontend\/src\//, /^backend\/src\/main\//, /^docs\/openapi\.json$/, /^docs\/db\//]

export const keepsHistory = (path) => HISTORY.some((pattern) => pattern.test(path))

export const isShown = (path) => SHOWN.some((pattern) => pattern.test(path)) && !keepsHistory(path)

export function retiredWordProblems(files) {
  return files
    .filter((file) => isShown(file.path))
    .flatMap((file) =>
      file.text.split('\n').flatMap((line, index) =>
        RETIRED.filter((word) => word.pattern.test(line.replace(MIGRATION_NAME, ''))).map(
          (word) => `${file.path}:${index + 1}: 廃止した ${word.concept} の語が残っている`,
        ),
      ),
    )
}
