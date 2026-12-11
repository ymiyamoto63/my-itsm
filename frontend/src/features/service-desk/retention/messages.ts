export const retentionMessages = {
  retention: {
    nav: 'データの保存期間',
    title: 'データの保存期間',
    lead: '終わった依頼や古い添付ファイルを、決めた期間が過ぎたら毎日 1 回まとめて削除します。削除したデータは元に戻せません。',
    policy: {
      heading: '保存期間',
      off: 'いまは削除していません。保存期間を決めて保存すると、次の夜から削除を始めます。',
      on: '毎日、保存期間を過ぎたデータを削除しています。',
      requestYears: '依頼 (年)',
      requestHint:
        '解決・完了になってから、最後の更新からこの年数が過ぎた依頼を、履歴や添付ファイルごと削除します。',
      attachmentYears: '添付ファイル (年)',
      attachmentHint:
        '依頼より短くできます。残す依頼でも、アップロードからこの年数が過ぎた添付ファイルを削除します。',
      serviceFileDays: '配布ファイル (公開の期限の後の日数)',
      serviceFileHint:
        '公開の期限を過ぎてからこの日数が過ぎた配布ファイルを削除します。0 なら期限の翌日に削除します。',
      endedCompanyDays: '契約の終わった顧客企業 (最後の契約の終わりの後の日数)',
      endedCompanyHint:
        'すべての契約が終わった顧客企業は、最後の契約の終わりからこの日数が過ぎたら、その会社の依頼と資産を削除し、その会社だけに所属するお客様のアカウントを止めて名前とメールアドレスを消します。',
      due: '次の削除で消える件数: 依頼 {requests} 件、添付ファイル {attachments} 件、配布ファイル {serviceFiles} 件、契約の終わった顧客企業 {endedCompanies} 社',
      save: '保存する',
      start: '削除を始める',
      stop: '削除を止める',
      confirm:
        '保存すると、次の削除で依頼 {requests} 件、添付ファイル {attachments} 件、配布ファイル {serviceFiles} 件と、契約の終わった顧客企業 {endedCompanies} 社のデータを削除します。削除したデータは元に戻せません。',
      stopConfirm: '保存期間による削除を止めますか？',
      saved: '保存期間を保存しました。',
      stopped: '保存期間による削除を止めました。',
      failed: '保存期間を保存できませんでした。',
    },
    holds: {
      heading: '削除の保留',
      lead: '訴訟や監査のために残すデータです。保留した顧客企業のお客様の依頼・資産・アカウントと、保留した依頼は、保存期間を過ぎても削除しません。',
      none: '保留はありません。',
      company: '顧客企業',
      chooseCompany: '顧客企業を選ぶ',
      request: '依頼のキー',
      requestPlaceholder: 'SD-12',
      add: '保留する',
      lift: '解除',
      liftConfirm: '「{name}」の保留を解除しますか？保存期間を過ぎていれば、次の削除で消えます。',
      placedBy: '{name} が {date} に保留',
      failed: '削除の保留を変更できませんでした。',
    },
  },
}
