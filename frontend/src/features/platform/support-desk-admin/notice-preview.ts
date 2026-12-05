const PLACEHOLDER = /\{\{\s*([a-z]+)\s*\}\}/g

export const sampleValues: Record<string, string> = {
  name: '山田 花子',
  key: 'IT-12',
  summary: 'VPN につながらない',
  link: 'https://support.example.com/requests/IT-12',
  sender: '担当者 さん',
  comment: '設定を見直しました。もう一度接続してみてください。',
  status: '解決済み',
  rating: '対応はいかがでしたか。依頼のページから 5 段階で評価をお願いします。\n',
}

export function renderPreview(text: string, values: Record<string, string>): string {
  return text.replace(PLACEHOLDER, (_, name: string) => values[name] ?? '')
}

export function unknownPlaceholders(text: string, allowed: readonly string[]): string[] {
  const found = [...text.matchAll(PLACEHOLDER)].map((match) => match[1] ?? '')
  return [...new Set(found.filter((name) => !allowed.includes(name)))].sort()
}
