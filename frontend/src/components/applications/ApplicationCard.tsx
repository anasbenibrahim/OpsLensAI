import type { Application } from '@/types/application.types'
import { Card } from '@/components/ui/Card'
import { Badge } from '@/components/ui/Badge'
export function ApplicationCard({application,status}:{application:Application;status?:string}) {
 return <Card><div className="flex items-start justify-between"><div><h3 className="font-semibold">{application.name}</h3><p className="mt-1 truncate text-sm text-slate-400">{application.healthUrl}</p></div>{status&&<Badge value={status}/>}</div></Card>
}
