export const changeMessages = {
  change: {
    record: {
      title: '変更の種類と切り戻し',
      lead: '変更の種類と、うまくいかなかったときに元へ戻す手順を残します。',
      type: '変更の種類',
      types: {
        STANDARD: '標準の変更',
        NORMAL: '通常の変更',
        EMERGENCY: '緊急の変更',
      },
      standardNote: '依頼の種類で標準の変更と決まっています。承認を待たずに進みます。',
      rollbackPlan: '切り戻し計画',
      save: '保存',
      saving: '保存中…',
      saved: '保存しました。',
      failed: '保存できませんでした。',
    },
    review: {
      title: '実施後のレビュー',
      lead: '変更を解決にしたら、結果と振り返りを残します。成功でなかったときは振り返りを書きます。',
      notYet: '依頼を解決にすると、レビューを残せます。',
      result: '結果',
      results: {
        SUCCESS: '成功',
        PARTIAL: '一部失敗',
        FAILED: '失敗',
      },
      notes: '振り返り',
      notesNeeded: '成功でなかったときは、振り返りを書きます。',
      save: 'レビューを保存',
    },
  },
}
