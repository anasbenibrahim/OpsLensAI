import type { Application } from '@/types/application.types'
import { Table, type TableColumn } from '@/components/ui/Table'
import { Button } from '@/components/ui/Button'
import { Badge } from '@/components/ui/Badge'
import { useNavigate } from 'react-router-dom'
export function ApplicationTable({applications,loading,statuses={},onToggle,onEdit,onDelete}:{applications:Application[];loading:boolean;statuses?:Record<string,string>;onToggle:(app:Application)=>void;onEdit:(app:Application)=>void;onDelete:(app:Application)=>void}) {
 const navigate=useNavigate()
 const columns:TableColumn<Application>[]=[
  {header:'Name',render:(a)=><span className="font-medium text-slate-100">{a.name}</span>},
  {header:'Health',render:(a)=><Badge value={statuses[String(a.id)] || 'UNKNOWN'} />},
  {header:'Health URL',render:(a)=><span className="block max-w-52 truncate text-slate-400" title={a.healthUrl}>{a.healthUrl}</span>},
  {header:'Owner',render:(a)=><span className="text-slate-300">{a.owner.fullName}</span>},
  {header:'Active',render:(a)=><button role="switch" aria-checked={a.active} aria-label={`Toggle ${a.name}`} onClick={(e)=>{e.stopPropagation();onToggle(a)}} className={`relative h-6 w-11 rounded-full ${a.active?'bg-blue-600':'bg-slate-600'}`}><span className={`absolute top-1 h-4 w-4 rounded-full bg-white transition ${a.active?'left-6':'left-1'}`}/></button>},
  {header:'Actions',render:(a)=><div className="flex gap-1" onClick={(e)=>e.stopPropagation()}><Button size="sm" variant="ghost" onClick={()=>navigate(`/applications/${a.id}`)}>View</Button><Button size="sm" variant="secondary" onClick={()=>onEdit(a)}>Edit</Button><Button size="sm" variant="danger" onClick={()=>onDelete(a)}>Delete</Button></div>}
 ]
 return <Table columns={columns} rows={applications} loading={loading} onRowClick={(a)=>navigate(`/applications/${a.id}`)} emptyMessage="No applications found"/>
}
