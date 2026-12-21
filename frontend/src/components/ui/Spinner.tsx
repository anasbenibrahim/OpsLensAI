import { LoaderCircle } from 'lucide-react'
export function Spinner({ size='md' }: { size?: 'sm'|'md'|'lg' }) {
  const cls = { sm:'h-4 w-4', md:'h-6 w-6', lg:'h-10 w-10' }[size]
  return <LoaderCircle aria-label="Loading" className={`${cls} animate-spin text-blue-400`} />
}
