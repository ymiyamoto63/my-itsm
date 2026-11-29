export const authMessages = {
  auth: {
    title: 'ログイン',
    subtitle: 'サービスデスクにログインします',
    email: 'メールアドレス',
    password: 'パスワード',
    submit: 'ログイン',
    submitting: 'ログイン中…',
    invalidCredentials: 'メールアドレスまたはパスワードが正しくありません。',
    unexpectedError: 'ログインできませんでした。時間をおいてもう一度お試しください。',
    signOut: 'ログアウト',
    devAccounts: '開発用アカウント (パスワードはすべて password)',
  },
  accountSetup: {
    title: 'パスワードの設定',
    greeting: '{name} さん、ようこそ。サインインに使うパスワードを決めてください。',
    password: '新しいパスワード',
    confirmation: 'もう一度入力',
    rule: '{count} 文字以上にしてください。',
    submit: 'パスワードを決めてサインイン',
    invalidLink:
      'このリンクは使えません。期限が切れたか、すでに使われています。管理者に招待をもう一度送ってもらってください。',
    failed: 'パスワードを設定できませんでした。時間をおいてもう一度お試しください。',
    problems: {
      tooShort: 'パスワードは {count} 文字以上にしてください。',
      tooLong: 'パスワードが長すぎます。短くしてください。',
      mismatch: '2 つのパスワードが一致しません。',
    },
  },
  role: {
    CUSTOMER: '顧客',
    AGENT: 'エージェント',
    ADMIN: '管理者',
  },
}
