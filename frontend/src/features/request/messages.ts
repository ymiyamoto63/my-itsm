export const requestMessages = {
  request: {
    details: '詳細',
    composer: {
      reply: '返信',
      internalNote: '社内メモ',
      replyPlaceholder: '依頼者への返信を書く',
      notePlaceholder: 'チーム内だけのメモを書く (依頼者には見えません)',
      reporterPlaceholder: '担当者への返信を書く',
      sendReply: '返信する',
      saveNote: 'メモを残す',
      sending: '送信中…',
      failed: '送信できませんでした。',
    },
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
