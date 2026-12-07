export const triageMessages = {
  triage: {
    title: '影響度と緊急度',
    hint: '影響度 (どれだけ広く困っているか) と緊急度 (どれだけ急ぐか) のマスを選ぶと、優先度が決まります。',
    impact: '影響度',
    urgency: '緊急度',
    level: {
      HIGH: '高',
      MEDIUM: '中',
      LOW: '低',
    },
    cell: '影響度 {impact}・緊急度 {urgency}: {priority}',
    current: '影響度 {impact}・緊急度 {urgency} で、優先度は {priority} です。',
    unset: 'まだ決めていません。',
    short: '影響度 {impact}・緊急度 {urgency}',
    unsetShort: '未設定',
    differs: '優先度をあとから手で変えたので、マスの優先度と違います。',
    saving: '保存中…',
    failed: '保存できませんでした。',
  },
}
