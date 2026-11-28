export const requestMessages = {
  request: {
    details: '詳細',
    status: {
      WAITING_FOR_SUPPORT: 'サポート待ち',
      IN_PROGRESS: '対応中',
      WAITING_FOR_CUSTOMER: 'お客様の返信待ち',
      RESOLVED: '解決済み',
      CLOSED: '完了',
    },
    priority: {
      HIGHEST: '最高',
      HIGH: '高',
      MEDIUM: '中',
      LOW: '低',
      LOWEST: '最低',
    },
    activity: {
      title: 'やり取り',
      empty: 'まだやり取りはありません。',
      internal: '社内メモ',
      statusChanged: '{actor} さんがステータスを「{from}」から「{to}」に変更しました',
      assigned: '{actor} さんが担当者を {to} さんにしました',
      unassigned: '{actor} さんが担当者を外しました',
      priorityChanged: '{actor} さんが優先度を「{from}」から「{to}」に変更しました',
    },
  },
}
