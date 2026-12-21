import { useEffect,useState } from 'react'
import { Plus } from 'lucide-react'
import { toast } from 'sonner'
import { applicationsApi } from '@/api/applications.api'
import { incidentsApi } from '@/api/incidents.api'
import { healthApi } from '@/api/health.api'
import type { Application,ApplicationRequest } from '@/types/application.types'
import type { Incident } from '@/types/incident.types'
import type { ApplicationHealth } from '@/types/health.types'
import { Card } from '@/components/ui/Card'
import { Button } from '@/components/ui/Button'
import { Modal } from '@/components/ui/Modal'
import { Skeleton } from '@/components/ui/Skeleton'
import { ErrorState } from '@/components/ui/ErrorState'
import { ApplicationForm } from '@/components/applications/ApplicationForm'
import { IncidentCard } from '@/components/incidents/IncidentCard'
import { ApplicationCard } from '@/components/applications/ApplicationCard'
import { ApiError } from '@/api/axios'

export function DashboardPage(){
 const [apps,setApps]=useState<Application[]>([]); const [incidents,setIncidents]=useState<Incident[]>([]); const [health,setHealth]=useState<Record<string,ApplicationHealth>>({})
 const [loading,setLoading]=useState(true); const [error,setError]=useState<string|null>(null); const [createOpen,setCreateOpen]=useState(false)
 const load=async()=>{setLoading(true);setError(null);try{const [a,i]=await Promise.all([applicationsApi.list({size:100}),incidentsApi.list({size:100,sort:'detectedAt,desc'})]);setApps(a.content);setIncidents(i.content);const results=await Promise.all(a.content.map(async(app)=>{try{return[String(app.id),await healthApi.get(String(app.id))] as const}catch{return[String(app.id),null] as const}}));setHealth(Object.fromEntries(results.filter((r):r is readonly [string,ApplicationHealth]=>Boolean(r[1]))))}catch(e){setError(e instanceof ApiError?e.message:'Failed to load dashboard')}finally{setLoading(false)}}
 useEffect(()=>{void load()},[])
 const create=async(data:ApplicationRequest)=>{try{await applicationsApi.create(data);setCreateOpen(false);toast.success('Application created');await load()}catch(e){toast.error(e instanceof ApiError?e.message:'Failed to create application')}}
 if(error)return <ErrorState message={error} retry={load}/>
 const open=incidents.filter((i)=>i.status==='OPEN'||i.status==='ACKNOWLEDGED')
 const atRisk=apps.filter((a)=>health[String(a.id)]?.currentStatus==='DOWN')
 const uptimeValues=Object.values(health).map((h)=>h.uptime24h); const avg=uptimeValues.length?uptimeValues.reduce((a,b)=>a+b,0)/uptimeValues.length:0
 const kpis=[{label:'Total applications',value:apps.length},{label:'Applications UP / DOWN',value:`${Object.values(health).filter((h)=>h.currentStatus==='UP').length} / ${Object.values(health).filter((h)=>h.currentStatus==='DOWN').length}`},{label:'Open incidents',value:open.length},{label:'Average uptime 24h',value:`${avg.toFixed(2)}%`}]
 return <div className="space-y-6"><div className="flex items-center justify-between"><div><h1 className="text-2xl font-semibold">Dashboard</h1><p className="text-sm text-slate-400">System status and incident overview</p></div><Button onClick={()=>setCreateOpen(true)}><Plus className="h-4 w-4"/>Add application</Button></div>
 <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">{loading?[1,2,3,4].map((n)=><Card key={n}><Skeleton className="h-16"/></Card>):kpis.map((k)=><Card key={k.label}><p className="text-sm text-slate-400">{k.label}</p><p className="mt-2 text-3xl font-semibold">{k.value}</p></Card>)}</div>
 <div className="grid gap-6 lg:grid-cols-2"><div className="space-y-3"><h2 className="font-semibold">Recent incidents</h2>{incidents.slice(0,5).map((i)=><IncidentCard key={String(i.id)} incident={i}/>)}{incidents.length===0&&<Card><p className="text-slate-400">No incidents found.</p></Card>}</div><div className="space-y-3"><h2 className="font-semibold">Applications at risk</h2>{atRisk.map((a)=><ApplicationCard key={String(a.id)} application={a} status="DOWN"/>)}{atRisk.length===0&&<Card><p className="text-slate-400">No applications are currently down.</p></Card>}</div></div>
 <Modal open={createOpen} title="Create application" onClose={()=>setCreateOpen(false)}><ApplicationForm onSubmit={create} onCancel={()=>setCreateOpen(false)}/></Modal></div>
}
