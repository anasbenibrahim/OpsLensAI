import type { Incident } from '@/types/incident.types'
import { Table, type TableColumn } from '@/components/ui/Table'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { formatDate } from '@/lib/formatters'
import { INCIDENT_TYPE_LABELS } from '@/lib/constants'
export function IncidentTable({incidents,loading,onAcknowledge,onResolve}:{incidents:Incident[];loading:boolean;onAcknowledge:(incident:Incident)=>void;onResolve:(incident:Incident)=>void}) {
 const columns:TableColumn<Incident>[]=[
  {header:'Application',render:(i)=><span className="font-medium">{i.applicationName}</span>},
  {header:'Type',render:(i)=><span>{INCIDENT_TYPE_LABELS[i.type]}</span>},
  {header:'Severity',render:(i)=><Badge value={i.severity}/>},
  {header:'Status',render:(i)=><Badge value={i.status}/>},
  {header:'Detected',render:(i)=><span className="font-mono text-xs text-slate-400">{formatDate(i.detectedAt)}</span>},
  {header:'Actions',render:(i)=><div className="flex gap-1" onClick={(e)=>e.stopPropagation()}><Button size="sm" variant="secondary" disabled={i.status==='ACKNOWLEDGED'||i.status==='RESOLVED'} onClick={()=>onAcknowledge(i)}>Acknowledge</Button><Button size="sm" variant="danger" disabled={i.status==='RESOLVED'} onClick={()=>onResolve(i)}>Resolve</Button></div>}
 ]
 return <Table columns={columns} rows={incidents} loading={loading} emptyMessage="No incidents found"/>
}
