import { useEffect,useState } from 'react'
import { toast } from 'sonner'
import { useIncidents } from '@/hooks/useIncidents'
import { applicationsApi } from '@/api/applications.api'
import type { Application } from '@/types/application.types'
import type { Incident,IncidentStatus,Severity } from '@/types/incident.types'
import { IncidentTable } from '@/components/incidents/IncidentTable'
import { Button } from '@/components/ui/Button'
import { ErrorState } from '@/components/ui/ErrorState'
import { ApiError } from '@/api/axios'

export function IncidentsPage(){
 const hook=useIncidents(); const [applications,setApplications]=useState<Application[]>([])
 useEffect(()=>{applicationsApi.list({size:100}).then((d)=>setApplications(d.content)).catch((e)=>toast.error(e instanceof ApiError?e.message:'Failed to load applications'))},[])
 const acknowledge=async(i:Incident)=>{try{await hook.acknowledge(String(i.id));toast.success('Incident acknowledged')}catch(e){toast.error(e instanceof ApiError?e.message:'Failed to acknowledge incident')}}
 const resolve=async(i:Incident)=>{try{await hook.resolve(String(i.id));toast.success('Incident resolved')}catch(e){toast.error(e instanceof ApiError?e.message:'Failed to resolve incident')}}
 return <div className="space-y-5"><div><h1 className="text-2xl font-semibold">Incidents</h1><p className="text-sm text-slate-400">{hook.totalElements} incidents</p></div>
 <div className="grid gap-3 sm:grid-cols-3"><select aria-label="Filter by status" value={hook.filters.status||''} onChange={(e)=>hook.setFilters({...hook.filters,status:(e.target.value||undefined) as IncidentStatus|undefined})} className="rounded-md border border-slate-600 bg-slate-900 px-3 py-2 text-sm"><option value="">All statuses</option><option>OPEN</option><option>ACKNOWLEDGED</option><option>RESOLVED</option></select><select aria-label="Filter by severity" value={hook.filters.severity||''} onChange={(e)=>hook.setFilters({...hook.filters,severity:(e.target.value||undefined) as Severity|undefined})} className="rounded-md border border-slate-600 bg-slate-900 px-3 py-2 text-sm"><option value="">All severities</option><option>LOW</option><option>MEDIUM</option><option>HIGH</option><option>CRITICAL</option></select><select aria-label="Filter by application" value={hook.filters.applicationId||''} onChange={(e)=>hook.setFilters({...hook.filters,applicationId:e.target.value||undefined})} className="rounded-md border border-slate-600 bg-slate-900 px-3 py-2 text-sm"><option value="">All applications</option>{applications.map((a)=><option key={String(a.id)} value={String(a.id)}>{a.name}</option>)}</select></div>
 {hook.error?<ErrorState message={hook.error} retry={hook.refresh}/>:<><IncidentTable incidents={hook.incidents} loading={hook.loading} onAcknowledge={acknowledge} onResolve={resolve}/><div className="flex items-center justify-between pt-3"><p className="text-sm text-slate-400">Page {hook.page+1}</p><div className="flex gap-2"><Button size="sm" variant="secondary" disabled={hook.page===0} onClick={()=>hook.goToPage(hook.page-1)}>Previous</Button><Button size="sm" variant="secondary" disabled={hook.page>=hook.totalPages-1} onClick={()=>hook.goToPage(hook.page+1)}>Next</Button></div></div></>}
 </div>
}
