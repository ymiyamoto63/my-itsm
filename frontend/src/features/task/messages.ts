export const taskMessages = {
  task: {
    statuses: {
      TODO: '未着手',
      IN_PROGRESS: '作業中',
      DONE: '完了',
    },
    nav: 'タスク',
    page: {
      title: 'タスク',
      lead: '自分と自分のチームに任されたタスクです。依頼を開いて状態を進めます。',
      views: 'タスクの見方',
      view: {
        MINE: '自分の担当',
        TEAMS: '自分のチーム',
        DONE: '完了',
      },
      empty: {
        MINE: 'あなたが担当する未完了のタスクはありません。',
        TEAMS: 'あなたのチームの未完了のタスクはありません。',
        DONE: '完了したタスクはまだありません。',
      },
    },
    card: {
      title: 'タスク',
      lead: '依頼の作業を分けて、チームや担当者に任せます。',
      progress: '{done} / {total} 完了',
      empty: 'タスクはまだありません。',
      newTitle: '新しいタスク',
      newTeam: '新しいタスクのチーム',
      newAssignee: '新しいタスクの担当者',
      noTeam: 'チームなし',
      noAssignee: '担当者なし',
      add: 'タスクを追加',
      remove: '削除',
      removeLabel: 'タスク「{title}」を削除',
      statusLabel: 'タスク「{title}」の状態',
      teamLabel: 'タスク「{title}」のチーム',
      assigneeLabel: 'タスク「{title}」の担当者',
      failed: 'タスクを保存できませんでした。',
    },
  },
}
