import type { ReactNode } from 'react'
import { Inbox } from 'lucide-react'
export function EmptyState({ message='No data found', action }: { message?: string; action?: ReactNode }) {
  return <div className="flex min-h-48 flex-col items-center justify-center gap-3 text-center text-slate-400"><Inbox className="h-8 w-8" /><p>{message}</p>{action}</div>
}
