import { forwardRef, type InputHTMLAttributes } from 'react'
type Props = InputHTMLAttributes<HTMLInputElement> & { label?: string; error?: string }
export const Input = forwardRef<HTMLInputElement, Props>(function Input({ label, error, id, className='', ...props }, ref) {
  return <div className="space-y-1.5">
    {label && <label htmlFor={id} className="block text-sm font-medium text-slate-300">{label}</label>}
    <input ref={ref} id={id} {...props} className={`w-full rounded-md border border-slate-600 bg-slate-900 px-3 py-2 text-slate-100 outline-none placeholder:text-slate-500 focus:border-blue-500 focus:ring-1 focus:ring-blue-500 ${error ? 'border-red-500' : ''} ${className}`} />
    {error && <p className="text-sm text-red-400">{error}</p>}
  </div>
})
