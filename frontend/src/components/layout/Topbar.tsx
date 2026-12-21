import { Menu, Sun } from 'lucide-react'
import { useAuth } from '@/contexts/AuthContext'
import { useState } from 'react'
export function Topbar({ openMenu }: { openMenu: () => void }) {
  const { user, isAdmin } = useAuth()
  const [solarized, setSolarized] = useState(() => localStorage.getItem('opslens-theme') === 'solarized-light')
  const toggleTheme = () => {
    const next = !solarized
    setSolarized(next)
    localStorage.setItem('opslens-theme', next ? 'solarized-light' : 'dark')
    document.documentElement.dataset.theme = next ? 'solarized-light' : 'dark'
  }
  return <header className="flex h-16 items-center justify-between border-b border-slate-700 bg-slate-900 px-4 md:px-6"><button aria-label="Open navigation" onClick={openMenu} className="rounded p-2 text-slate-400 hover:bg-slate-800 md:hidden"><Menu /></button><div className="hidden text-sm text-slate-400 md:block">Operations overview</div><div className="flex items-center gap-4"><button onClick={toggleTheme} className="inline-flex items-center gap-2 rounded-md border border-slate-700 px-3 py-2 text-xs text-slate-300 hover:bg-slate-800" aria-label="Toggle Solarized Light theme"><Sun className="h-4 w-4" />{solarized ? 'Solarized Light' : 'Dark theme'}</button><div className="text-right"><p className="text-sm font-medium">{user?.fullName}</p>{isAdmin && <p className="text-xs text-blue-400">ADMIN</p>}</div></div></header>
}
