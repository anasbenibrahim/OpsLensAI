import { Activity, AlertTriangle, LayoutDashboard, LogOut, Server, X } from 'lucide-react'
import { NavLink } from 'react-router-dom'
import { useAuth } from '@/contexts/AuthContext'
export function Sidebar({ open, close }: { open: boolean; close: () => void }) {
  const { logout } = useAuth()
  const links = [
    { to:'/dashboard', label:'Dashboard', icon:LayoutDashboard },
    { to:'/applications', label:'Applications', icon:Server },
    { to:'/incidents', label:'Incidents', icon:AlertTriangle },
  ]
  return <>
    {open && <button aria-label="Close navigation overlay" className="fixed inset-0 z-40 bg-black/60 md:hidden" onClick={close} />}
    <aside className={`fixed inset-y-0 left-0 z-50 flex w-64 flex-col border-r border-slate-700 bg-slate-900 transition-transform md:static md:translate-x-0 ${open ? 'translate-x-0' : '-translate-x-full'}`}>
      <div className="flex h-[76px] items-center justify-between border-b border-slate-800 px-5"><div><div className="flex items-center gap-2.5 font-semibold tracking-tight text-slate-100"><span className="grid h-8 w-8 place-items-center rounded-lg bg-indigo-500/15"><Activity className="h-4 w-4 text-indigo-400" /></span>OpsLens <span className="text-indigo-400">AI</span></div><p className="ml-10 mt-0.5 text-[9px] font-semibold tracking-[.18em] text-slate-500">AI OBSERVABILITY</p></div><button aria-label="Close navigation" className="md:hidden" onClick={close}><X /></button></div>
      <div className="px-5 pb-2 pt-7 text-[10px] font-semibold uppercase tracking-[.16em] text-slate-600">Workspace</div><nav className="flex-1 space-y-1 px-3">{links.map(({to,label,icon:Icon}) => <NavLink key={to} to={to} onClick={close} className={({isActive}) => `flex items-center gap-3 rounded-lg px-3 py-2.5 text-[13px] font-medium transition-colors ${isActive ? 'border border-indigo-400/10 bg-indigo-500/10 text-indigo-300' : 'text-slate-400 hover:bg-slate-800/70 hover:text-slate-100'}`}><Icon className="h-[17px] w-[17px]" />{label}</NavLink>)}</nav>
      <div className="m-3 border-t border-slate-800 pt-3"><button onClick={logout} className="flex w-full items-center gap-3 rounded-lg px-3 py-2.5 text-[13px] text-slate-400 hover:bg-slate-800 hover:text-slate-100"><LogOut className="h-4 w-4" />Logout</button></div>
    </aside>
  </>
}
