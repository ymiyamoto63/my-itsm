export const problemMessages = {
  problem: {
    record: {
      title: '原因と回避策',
      lead: '調べて分かった根本原因と、恒久対策までのあいだ使える回避策を残します。結び付いたインシデントの画面にも回避策が出ます。',
      rootCause: '根本原因',
      workaround: '回避策',
      knownError: '既知のエラーにする (原因が分かり、回避策がある)',
      knownErrorNeedsWorkaround: '既知のエラーにするには回避策を書きます。',
      fixChange: '恒久対策の変更',
      noFixChange: 'まだありません',
      openFixChange: '{key} を開く',
      save: '保存',
      saving: '保存中…',
      saved: '保存しました。',
      failed: '保存できませんでした。',
    },
    knownErrors: {
      nav: '既知のエラー',
      title: '既知のエラー',
      lead: '根本原因が分かり、回避策のある問題です。同じ症状のインシデントが来たら、ここで回避策を探します。',
      search: '要約・原因・回避策の語で探す',
      empty: '既知のエラーはありません。',
    },
    workaround: {
      title: '問題 {key} の回避策',
      knownError: '既知のエラー',
    },
  },
}
