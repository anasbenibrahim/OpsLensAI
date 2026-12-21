import type { PageResponse } from '@/types/application.types'
import type { HealthCheckResult } from '@/types/health.types'
import { Table, type TableColumn } from '@/components/ui/Table'
import { Badge } from '@/components/ui/Badge'
import { formatDate,formatDuration } from '@/lib/formatters'
import { Button } from '@/components/ui/Button'
export function HealthHistoryTable({data,loading,onPage}:{data:PageResponse<HealthCheckResult>|null;loading:boolean;onPage:(page:number)=>void}) {
 const columns:TableColumn<HealthCheckResult>[]=[
  {header:'Time',render:(r)=><span className="font-mono text-xs">{formatDate(r.checkedAt)}</span>},
  {header:'Status',render:(r)=><Badge value={r.status}/>},
  {header:'HTTP',render:(r)=><span className="font-mono">{r.httpStatus ?? '-'}</span>},
  {header:'Response',render:(r)=><span>{formatDuration(r.responseTimeMs)}</span>},
  {header:'Error',render:(r)=><span className="block max-w-64 truncate text-slate-400" title={r.errorMessage||''}>{r.errorMessage||'-'}</span>}
 ]
 return <><Table columns={columns} rows={data?.content||[]} loading={loading}/>{data&&<div className="flex justify-end gap-2 pt-3"><Button size="sm" variant="secondary" disabled={data.first} onClick={()=>onPage(data.page-1)}>Previous</Button><Button size="sm" variant="secondary" disabled={data.last} onClick={()=>onPage(data.page+1)}>Next</Button></div>}</>
}
