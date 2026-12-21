import type { Incident } from '@/types/incident.types'
import { Card } from '@/components/ui/Card'
import { Badge } from '@/components/ui/Badge'
import { formatRelative } from '@/lib/formatters'
export function IncidentCard({incident}:{incident:Incident}) {return <Card><div className="flex justify-between gap-3"><div><p className="font-medium">{incident.applicationName}</p><p className="mt-1 text-sm text-slate-400">{incident.message}</p><p className="mt-2 text-xs text-slate-500">{formatRelative(incident.detectedAt)}</p></div><div className="flex gap-1"><Badge value={incident.severity}/><Badge value={incident.status}/></div></div></Card>}
