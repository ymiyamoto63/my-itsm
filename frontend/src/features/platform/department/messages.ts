export const departmentMessages = {
  department: {
    nav: '主管部',
    title: '主管部',
    lead: 'サービスを提供する自社の部門です。サポート窓口ごとに 1 つの主管部を選び、主管部に所属するエージェントがその窓口を扱います。1 人が複数の主管部に所属できます。所属者は管理者と、その主管部の責任者が決めます。',
    empty: 'まだ主管部がありません。',
    add: '主管部を追加',
    name: '主管部の名前',
    members: '所属者とロール',
    membersHint:
      '所属者だけが、この主管部のサポート窓口の依頼を見て対応できます。管理者はいつでも扱えます。責任者は、この主管部の所属者とロールを変えられます。',
    notMember: '所属しない',
    roles: {
      LEAD: '責任者',
      REGULAR: '社員',
      CONTRACT: '派遣・外部委託',
    },
    systemRoles: {
      LEAD: '管理者',
      REGULAR: '社員',
      CONTRACT: '派遣・外部委託',
    },
    systemHint:
      'このシステムを管理する部門です。管理者はアプリ全体の管理者になり、社員はこの部門のサポート窓口でこのシステムへの問い合わせに回答します。管理者は 1 人以上必要で、削除できません。',
    roleMembers: '{role}: {names}',
    noMembers: '所属者はいません',
    nameByAdmin: '名前を変えられるのは管理者だけです。',
    save: '保存',
    saving: '保存中…',
    cancel: 'やめる',
    edit: '編集',
    editLabel: '{name} を編集',
    delete: '削除',
    deleteLabel: '{name} を削除',
    deleteConfirm: '主管部「{name}」を削除しますか。',
    inUse: '同じ名前の主管部があるか、この主管部のサポート窓口が残っています。',
    failed: '保存できませんでした。',
  },
}
