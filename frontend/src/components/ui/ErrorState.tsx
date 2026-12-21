import { AlertTriangle } from 'lucide-react'
import { Button } from './Button'
export function ErrorState({ message, retry }: { message: string; retry?: () => void }) {
  return <div className="flex flex-col items-center gap-3 rounded-lg border border-red-900/50 bg-red-950/20 p-8 text-red-300"><AlertTriangle /><p>{message}</p>{retry && <Button variant="secondary" onClick={retry}>Retry</Button>}</div>
}
