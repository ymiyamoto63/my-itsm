export const userAdminMessages = {
  userAdmin: {
    nav: 'ユーザー',
    title: 'ユーザー',
    lead: 'お客様とスタッフのアカウントを管理します。招待した人は、メールのリンクからパスワードを決めてログインします。',
    invite: {
      title: 'ユーザーを招待',
      email: 'メールアドレス',
      displayName: '表示名',
      role: 'ロール',
      submit: '招待する',
      sent: '{name} さんに招待のメールを送りました。メールが届かないときは、このリンクを本人に伝えてください。',
      link: '招待のリンク',
    },
    search: '名前かメールアドレスで探す',
    roleFilter: 'ロールで絞り込む',
    allRoles: 'すべてのロール',
    none: '条件に合うユーザーはいません。',
    limited: '最初の {count} 件を表示しています。名前かメールアドレスで絞り込んでください。',
    columns: {
      name: '名前',
      email: 'メールアドレス',
      role: 'ロール',
      status: '状態',
    },
    status: {
      INVITED: '招待中',
      ACTIVE: '有効',
      DEACTIVATED: '無効',
    },
    pick: '一覧からユーザーを選ぶと、ここで編集できます。',
    edit: {
      displayName: '表示名',
      role: 'ロール',
      active: 'ログインを許可する',
      activeHint:
        '外すと、このユーザーはすぐにログインできなくなります。担当していた依頼や履歴はそのまま残ります。',
      self: '自分のロールとログインの許可は変えられません。',
      save: '保存',
      saved: '保存しました。',
      resend: '招待をもう一度送る',
      resendHint: 'まだパスワードを決めていません。送り直すと、前のリンクは使えなくなります。',
    },
    adminsHint:
      '管理者は、主管部「システム管理部」の管理者です。管理者にする・外すときは「主管部」の画面で変えます。',
    failed: '保存できませんでした。',
  },
}
