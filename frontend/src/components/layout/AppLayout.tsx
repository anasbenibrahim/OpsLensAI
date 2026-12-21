import { useState } from 'react'
import { Outlet } from 'react-router-dom'
import { Sidebar } from './Sidebar'
import { Topbar } from './Topbar'
export function AppLayout() {
  const [open,setOpen]=useState(false)
  return <div className="flex min-h-screen bg-slate-900 text-slate-100"><Sidebar open={open} close={()=>setOpen(false)} /><div className="min-w-0 flex-1"><Topbar openMenu={()=>setOpen(true)} /><main className="p-4 md:p-6"><Outlet /></main></div></div>
}
