export function formatDate(iso: string): string {
  return new Intl.DateTimeFormat(undefined, { month: 'short', day: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' }).format(new Date(iso))
}
export function formatRelative(iso: string): string {
  const diff = new Date(iso).getTime() - Date.now()
  const minutes = Math.round(diff / 60000)
  if (Math.abs(minutes) < 60) return new Intl.RelativeTimeFormat(undefined, { numeric: 'always' }).format(minutes, 'minute')
  const hours = Math.round(minutes / 60)
  if (Math.abs(hours) < 24) return new Intl.RelativeTimeFormat(undefined, { numeric: 'always' }).format(hours, 'hour')
  return new Intl.RelativeTimeFormat(undefined, { numeric: 'always' }).format(Math.round(hours / 24), 'day')
}
export function formatDuration(ms: number | null): string {
  if (ms == null) return '-'
  return ms >= 1000 ? `${(ms / 1000).toFixed(1)} s` : `${ms} ms`
}
export function formatUptime(percent: number): string {
  return percent >= 99.995 ? '100%' : `${percent.toFixed(percent % 1 === 0 ? 0 : 2)}%`
}
