export const teamMessages = {
  team: {
    lead: '依頼を受け持つエージェントのまとまりです。依頼に担当チームを付けて、キューでチームごとに絞り込めます。',
    empty: 'まだチームがありません。',
    add: 'チームを追加',
    full: 'チームは 1 つのサポート窓口に {count} 個までです。',
    name: 'チームの名前',
    members: 'メンバー',
    membersHint:
      'サポート窓口の主管部に所属する人から選べます。主管部から外れた人は、チームからも外れます。',
    noMembers: 'メンバーはいません',
    assignment: '担当者の割り当て',
    assignmentHint:
      '依頼にこのチームを付けたとき、担当者がいなければ、サインインできるメンバーから自動で選びます。',
    requestTypes: '受け持つリクエストタイプ',
    requestTypesHint:
      'これらのリクエストタイプで届いた依頼に、このチームを担当チームとして付けます。1 つのリクエストタイプを受け持つのは 1 チームだけです。',
    handles: '受け持ち: {types}',
    assignments: {
      MANUAL: '自動で割り当てない',
      ROUND_ROBIN: 'メンバーに順番に割り当てる',
      FEWEST_OPEN: '未解決の依頼が最も少ない人に割り当てる',
    },
    save: '保存',
    saving: '保存中…',
    cancel: 'やめる',
    edit: '編集',
    editLabel: '{name} を編集',
    delete: '削除',
    deleteLabel: '{name} を削除',
    deleteConfirm: 'チーム「{name}」を削除しますか。依頼の担当チームは外れます。',
    duplicate: '同じ名前のチームがあります。',
    failed: '保存できませんでした。',
  },
}
