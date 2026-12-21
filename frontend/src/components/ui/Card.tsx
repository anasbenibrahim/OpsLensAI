import type { ReactNode } from 'react'
export function Card({ title, children, className='' }: { title?: ReactNode; children: ReactNode; className?: string }) {
  return <section className={`rounded-xl border border-[#202b3c] bg-[#111927] transition-colors hover:border-[#29364a] ${className}`}>
    {title && <div className="border-b border-[#202b3c] px-5 py-4">{typeof title === 'string' ? <h2 className="font-semibold text-slate-100">{title}</h2> : title}</div>}
    <div className="p-5">{children}</div>
  </section>
}
