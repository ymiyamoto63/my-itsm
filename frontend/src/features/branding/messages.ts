export const brandingMessages = {
  branding: {
    nav: 'テナントの設定',
    title: 'テナントの設定',
    lead: 'サービスデスクの名前とロゴを決めます。画面の左上、サインインの画面、送信するメールの差出人に表示されます。',
    name: {
      title: '名前',
      label: 'サービスデスクの名前',
      hint: '会社や組織の名前など。100 文字まで。',
      save: '名前を保存',
      saved: '保存しました',
      failed: '保存できませんでした。名前を確かめてください。',
    },
    logo: {
      title: 'ロゴ',
      current: '今のロゴ',
      none: 'ロゴはありません。名前の最初の文字を表示します。',
      hint: 'PNG・JPEG・GIF・WebP の画像で、512 KB まで。正方形に近い画像がきれいに表示されます。',
      choose: '画像を選ぶ',
      remove: 'ロゴを外す',
      wrongType: 'PNG・JPEG・GIF・WebP の画像を選んでください。',
      tooLarge: '512 KB までの画像を選んでください。',
      failed: 'ロゴを変えられませんでした。',
    },
    export: {
      title: 'データの書き出し',
      lead: 'このテナントのすべてのデータ (利用者、依頼、コメント、添付ファイル、設定など) を、表ごとの JSON Lines にまとめた ZIP ファイルでダウンロードします。パスワードやトークンは含みません。書き出したことは監査ログに残ります。',
      download: 'ZIP をダウンロード',
    },
  },
}
