type BadgeValue = string
const styles: Record<string,string> = {
  UP:'bg-emerald-500/15 text-emerald-400 border-emerald-500/30', DOWN:'bg-red-500/15 text-red-400 border-red-500/30', UNKNOWN:'bg-slate-500/15 text-slate-400 border-slate-500/30',
  OPEN:'bg-amber-500/15 text-amber-400 border-amber-500/30', ACKNOWLEDGED:'bg-blue-500/15 text-blue-400 border-blue-500/30', RESOLVED:'bg-emerald-500/15 text-emerald-400 border-emerald-500/30',
  LOW:'bg-slate-500/15 text-slate-300 border-slate-500/30', MEDIUM:'bg-amber-500/15 text-amber-400 border-amber-500/30', HIGH:'bg-orange-500/15 text-orange-400 border-orange-500/30', CRITICAL:'bg-red-500/15 text-red-400 border-red-500/30',
}
export function Badge({ value }: { value: BadgeValue }) {
  return <span className={`inline-flex w-fit shrink-0 items-center whitespace-nowrap rounded-full border px-2.5 py-1 text-[10px] font-semibold leading-none tracking-wide ${styles[value] || styles.UNKNOWN}`}>{value.replaceAll('_',' ')}</span>
}
