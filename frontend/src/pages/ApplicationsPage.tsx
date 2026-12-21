import { useEffect, useState } from 'react'
import { toast } from 'sonner'
import { Search } from 'lucide-react'
import { useApplications } from '@/hooks/useApplications'
import { ApplicationTable } from '@/components/applications/ApplicationTable'
import { ApplicationForm } from '@/components/applications/ApplicationForm'
import { Modal } from '@/components/ui/Modal'
import { Button } from '@/components/ui/Button'
import { ErrorState } from '@/components/ui/ErrorState'
import { ApiError } from '@/api/axios'
import { healthApi } from '@/api/health.api'
import type { Application, ApplicationRequest } from '@/types/application.types'

export function ApplicationsPage(){
 const hook=useApplications(); const [search,setSearch]=useState(hook.filters.search); const [statuses,setStatuses]=useState<Record<string,string>>({})
 const [formOpen,setFormOpen]=useState(false); const [editing,setEditing]=useState<Application|null>(null); const [deleting,setDeleting]=useState<Application|null>(null)
 useEffect(()=>{const timer=setTimeout(()=>{if(search!==hook.filters.search)hook.setFilters({...hook.filters,search})},300);return()=>clearTimeout(timer)},[search]) // eslint-disable-line react-hooks/exhaustive-deps
 useEffect(()=>{let active=true;Promise.all(hook.applications.map(async(a)=>{try{const h=await healthApi.get(String(a.id));return[String(a.id),h.currentStatus] as const}catch{return[String(a.id),'UNKNOWN'] as const}})).then((rows)=>{if(active)setStatuses(Object.fromEntries(rows))});return()=>{active=false}},[hook.applications])
 const save=async(data:ApplicationRequest)=>{try{if(editing)await hook.update(String(editing.id),data);else await hook.create(data);setFormOpen(false);setEditing(null);toast.success(editing?'Application updated':'Application created')}catch(e){toast.error(e instanceof ApiError?e.message:'Failed to save application')}}
 const remove=async()=>{if(!deleting)return;try{await hook.delete(String(deleting.id));setDeleting(null);toast.success('Application deleted')}catch(e){toast.error(e instanceof ApiError?e.message:'Failed to delete application')}}
 const toggle=async(app:Application)=>{try{await hook.toggle(String(app.id));toast.success(app.active?'Application paused':'Application activated')}catch(e){toast.error(e instanceof ApiError?e.message:'Failed to toggle application')}}
 return <div className="space-y-5">
  <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between"><div><h1 className="text-2xl font-semibold">Applications</h1><p className="text-sm text-slate-400">{hook.totalElements} monitored applications</p></div><Button onClick={()=>{setEditing(null);setFormOpen(true)}}>New application</Button></div>
  <div className="flex flex-col gap-3 sm:flex-row"><div className="relative flex-1"><Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-500"/><input aria-label="Search applications" value={search} onChange={(e)=>setSearch(e.target.value)} placeholder="Search applications..." className="w-full rounded-md border border-slate-600 bg-slate-900 py-2 pl-9 pr-3 text-sm outline-none focus:border-blue-500"/></div><select aria-label="Filter active applications" value={hook.filters.active===undefined?'all':hook.filters.active?'active':'inactive'} onChange={(e)=>hook.setFilters({...hook.filters,active:e.target.value==='all'?undefined:e.target.value==='active'})} className="rounded-md border border-slate-600 bg-slate-900 px-3 py-2 text-sm"><option value="all">All statuses</option><option value="active">Active</option><option value="inactive">Inactive</option></select></div>
  {hook.error?<ErrorState message={hook.error} retry={hook.refresh}/>:<><ApplicationTable applications={hook.applications} loading={hook.loading} statuses={statuses} onToggle={toggle} onEdit={(a)=>{setEditing(a);setFormOpen(true)}} onDelete={setDeleting}/><div className="flex items-center justify-between pt-3"><p className="text-sm text-slate-400">Page {hook.page+1} of {Math.max(hook.totalPages,1)}</p><div className="flex gap-2"><Button size="sm" variant="secondary" disabled={hook.page===0} onClick={hook.prevPage}>Previous</Button><Button size="sm" variant="secondary" disabled={hook.page>=hook.totalPages-1} onClick={hook.nextPage}>Next</Button></div></div></>}
  <Modal open={formOpen} title={editing?'Edit application':'Create application'} onClose={()=>setFormOpen(false)}><ApplicationForm application={editing} onSubmit={save} onCancel={()=>setFormOpen(false)}/></Modal>
  <Modal open={Boolean(deleting)} title="Delete application" onClose={()=>setDeleting(null)}><p className="mb-5 text-slate-300">Delete <strong>{deleting?.name}</strong>? This action cannot be undone.</p><div className="flex justify-end gap-2"><Button variant="secondary" onClick={()=>setDeleting(null)}>Cancel</Button><Button variant="danger" onClick={remove}>Delete</Button></div></Modal>
 </div>
}
