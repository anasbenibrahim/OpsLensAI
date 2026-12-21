import { formatUptime } from '@/lib/formatters'
export function UptimeBar({uptime}:{uptime:number}) {
 return <div><div className="mb-2 flex justify-between text-sm"><span className="text-slate-400">24h uptime</span><span className="font-mono text-slate-200">{formatUptime(uptime)}</span></div><div className="h-2 overflow-hidden rounded-full bg-slate-700"><div className="h-full rounded-full bg-emerald-500" style={{width:`${Math.max(0,Math.min(100,uptime))}%`}}/></div></div>
}
