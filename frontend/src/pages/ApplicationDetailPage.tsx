import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { toast } from 'sonner'
import { applicationsApi } from '@/api/applications.api'
import { incidentsApi } from '@/api/incidents.api'
import type { Application, ApplicationRequest } from '@/types/application.types'
import type { Incident } from '@/types/incident.types'
import { useHealth } from '@/hooks/useHealth'
import { Card } from '@/components/ui/Card'
import { Button } from '@/components/ui/Button'
import { Modal } from '@/components/ui/Modal'
import { Skeleton } from '@/components/ui/Skeleton'
import { ErrorState } from '@/components/ui/ErrorState'
import { ApplicationForm } from '@/components/applications/ApplicationForm'
import { HealthBadge } from '@/components/health/HealthBadge'
import { UptimeBar } from '@/components/health/UptimeBar'
import { HealthHistoryTable } from '@/components/health/HealthHistoryTable'
import { IncidentCard } from '@/components/incidents/IncidentCard'
import { ApiError } from '@/api/axios'
import { formatDate,formatDuration } from '@/lib/formatters'

export function ApplicationDetailPage(){
 const {id=''}=useParams(); const navigate=useNavigate(); const health=useHealth(id)
 const [app,setApp]=useState<Application|null>(null); const [loadingApp,setLoadingApp]=useState(true); const [appError,setAppError]=useState<string|null>(null)
 const [incidents,setIncidents]=useState<Incident[]>([]); const [tab,setTab]=useState<'history'|'incidents'>('history'); const [editing,setEditing]=useState(false); const [deleting,setDeleting]=useState(false)
 const loadApp=async()=>{setLoadingApp(true);setAppError(null);try{setApp(await applicationsApi.get(id))}catch(e){setAppError(e instanceof ApiError?e.message:'Failed to load application')}finally{setLoadingApp(false)}}
 const loadIncidents=async()=>{try{const d=await incidentsApi.forApplication(id);setIncidents(d.content)}catch(e){toast.error(e instanceof ApiError?e.message:'Failed to load incidents')}}
 useEffect(()=>{if(id){void loadApp();void loadIncidents()}},[id])
 const save=async(data:ApplicationRequest)=>{try{await applicationsApi.update(id,data);setEditing(false);await loadApp();toast.success('Application updated')}catch(e){toast.error(e instanceof ApiError?e.message:'Failed to update application')}}
 const remove=async()=>{try{await applicationsApi.remove(id);toast.success('Application deleted');navigate('/applications')}catch(e){toast.error(e instanceof ApiError?e.message:'Failed to delete application')}}
 const toggle=async()=>{try{await applicationsApi.toggle(id);await loadApp();toast.success('Application status updated')}catch(e){toast.error(e instanceof ApiError?e.message:'Failed to toggle application')}}
 const check=async()=>{try{await health.checkNow();await loadIncidents();toast.success('Health check completed')}catch(e){toast.error(e instanceof ApiError?e.message:'Health check failed')}}
 if(loadingApp||health.loading) return <div className="space-y-4"><Skeleton className="h-10 w-64"/><Skeleton className="h-48"/></div>
 if(appError||health.error) return <ErrorState message={appError||health.error||'Failed'} retry={()=>{void loadApp();void health.refresh()}}/>
 if(!app) return null
 return <div className="space-y-5"><div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between"><div><h1 className="text-2xl font-semibold">{app.name}</h1><a href={app.healthUrl} target="_blank" rel="noreferrer" className="text-sm text-blue-400 hover:underline">{app.healthUrl}</a><p className="mt-2 max-w-2xl text-slate-400">{app.description||'No description'}</p></div><div className="flex gap-2"><Button variant="secondary" onClick={()=>setEditing(true)}>Edit</Button><Button variant={app.active?'secondary':'primary'} onClick={toggle}>{app.active?'Deactivate':'Activate'}</Button><Button variant="danger" onClick={()=>setDeleting(true)}>Delete</Button></div></div>
 {health.health&&<Card><div className="grid gap-6 md:grid-cols-2 lg:grid-cols-4"><div><p className="mb-2 text-sm text-slate-400">Status</p><HealthBadge status={health.health.currentStatus}/></div><div><p className="text-sm text-slate-400">Last check</p><p className="mt-1 font-mono text-sm">{health.health.lastCheckAt?formatDate(health.health.lastCheckAt):'Never'}</p></div><div><p className="text-sm text-slate-400">Response time</p><p className="mt-1">{formatDuration(health.health.lastResponseTimeMs)}</p></div><div><p className="text-sm text-slate-400">Consecutive failures</p><p className="mt-1">{health.health.consecutiveFailures}</p></div></div><div className="mt-6 grid gap-6 md:grid-cols-2"><UptimeBar uptime={health.health.uptime24h}/><div><p className="mb-2 text-sm text-slate-400">Checks in 24h</p><p>{health.health.upChecks24h} UP / {health.health.totalChecks24h} total</p></div></div><div className="mt-6"><Button onClick={check}>Check now</Button></div></Card>}
 <div className="border-b border-slate-700"><button onClick={()=>setTab('history')} className={`px-4 py-3 text-sm ${tab==='history'?'border-b-2 border-blue-500 text-blue-400':'text-slate-400'}`}>Health history</button><button onClick={()=>setTab('incidents')} className={`px-4 py-3 text-sm ${tab==='incidents'?'border-b-2 border-blue-500 text-blue-400':'text-slate-400'}`}>Incidents</button></div>
 {tab==='history'?<Card><HealthHistoryTable data={health.history} loading={health.loading} onPage={health.goToHistoryPage}/></Card>:<div className="grid gap-3">{incidents.length?incidents.map((i)=><IncidentCard key={String(i.id)} incident={i}/>):<Card><p className="text-slate-400">No incidents for this application.</p></Card>}</div>}
 <Modal open={editing} title="Edit application" onClose={()=>setEditing(false)}><ApplicationForm application={app} onSubmit={save} onCancel={()=>setEditing(false)}/></Modal>
 <Modal open={deleting} title="Delete application" onClose={()=>setDeleting(false)}><p className="mb-5 text-slate-300">Delete this application?</p><div className="flex justify-end gap-2"><Button variant="secondary" onClick={()=>setDeleting(false)}>Cancel</Button><Button variant="danger" onClick={remove}>Delete</Button></div></Modal>
 </div>
}
