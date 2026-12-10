export const serviceFileMessages = {
  serviceFile: {
    heading: '配布ファイル',
    lead: '主管部が配るファイルです。クリックするとダウンロードします。',
    add: 'ファイルを追加',
    empty: '配布ファイルはまだありません。',
    expires: '{date} まで',
    uploadedBy: '{name} が登録',
    state: {
      AWAITING_APPROVAL: '承認待ち',
      PUBLISHED: '公開中',
      DECLINED: '却下',
    },
    expired: '期限切れ',
    approvalRequest: '承認の依頼 {key}',
    deleteConfirm: '「{title}」を削除しますか？お客様もダウンロードできなくなります。',
    form: {
      heading: 'ファイルを配る',
      file: 'ファイル',
      fileHint: '1 つ 10 MB まで。',
      title: '題名',
      expiresAt: '公開の期限 (任意)',
      expiresHint: '期限を過ぎると、お客様の一覧から消えます。',
      customers: '配る顧客',
      approvalNote:
        '主管部の責任者が特定の顧客かスタッフだけに配るときは、すぐに公開します。それ以外は、ほかの責任者の承認を受けてから公開します。',
      submit: '登録する',
      cancel: 'やめる',
      published: '「{title}」を公開しました。',
      awaiting: '「{title}」の承認を依頼しました ({key})。承認されると公開します。',
    },
  },
}
