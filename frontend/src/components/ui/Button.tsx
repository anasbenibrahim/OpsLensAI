import type { ButtonHTMLAttributes, ReactNode } from 'react'
import { Spinner } from './Spinner'
type Props = ButtonHTMLAttributes<HTMLButtonElement> & { variant?: 'primary'|'secondary'|'danger'|'ghost'; size?: 'sm'|'md'|'lg'; loading?: boolean; children: ReactNode }
export function Button({ variant='primary', size='md', loading=false, children, className='', disabled, ...props }: Props) {
  const variants = { primary:'bg-blue-600 hover:bg-blue-500 text-white', secondary:'bg-slate-700 hover:bg-slate-600 text-slate-100', danger:'bg-red-600 hover:bg-red-500 text-white', ghost:'hover:bg-slate-800 text-slate-300' }
  const sizes = { sm:'px-3 py-1.5 text-sm', md:'px-4 py-2 text-sm', lg:'px-5 py-3 text-base' }
  return <button {...props} disabled={disabled || loading} className={`inline-flex items-center justify-center gap-2 rounded-md font-medium outline-none transition focus-visible:ring-2 focus-visible:ring-blue-500 disabled:cursor-not-allowed disabled:opacity-50 ${variants[variant]} ${sizes[size]} ${className}`}>
    {loading && <Spinner size="sm" />} {children}
  </button>
}
