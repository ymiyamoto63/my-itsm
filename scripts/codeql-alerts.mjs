export function alertsOf(alerts, category) {
  return alerts
    .filter((alert) => alert.most_recent_instance?.category === category)
    .map((alert) => {
      const location = alert.most_recent_instance.location
      const where = location?.path ? `${location.path}:${location.start_line ?? 0}` : '(場所なし)'
      return `${where} ${alert.rule?.id}: ${alert.most_recent_instance.message?.text ?? ''} ${alert.html_url ?? ''}`.trimEnd()
    })
}
