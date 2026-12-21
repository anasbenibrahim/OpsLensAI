import type { ReactNode } from 'react'
import { Skeleton } from './Skeleton'
import { EmptyState } from './EmptyState'
export type TableColumn<T> = { header: string; render: (row: T) => ReactNode; className?: string }
export function Table<T>({ columns, rows, loading=false, onRowClick, emptyMessage }: { columns: TableColumn<T>[]; rows: T[]; loading?: boolean; onRowClick?: (row: T) => void; emptyMessage?: string }) {
  return <div className="overflow-x-auto">
    <table className="w-full text-left text-sm">
      <thead className="border-b border-slate-700 text-xs uppercase text-slate-400"><tr>{columns.map((c) => <th key={c.header} className={`px-4 py-3 ${c.className || ''}`}>{c.header}</th>)}</tr></thead>
      <tbody>{loading ? <tr><td colSpan={columns.length} className="p-4"><div className="space-y-2">{[1,2,3].map((n) => <Skeleton key={n} className="h-10" />)}</div></td></tr> : rows.length === 0 ? <tr><td colSpan={columns.length}><EmptyState message={emptyMessage} /></td></tr> : rows.map((row, i) => <tr key={i} onClick={() => onRowClick?.(row)} className={`border-b border-slate-700/60 ${onRowClick ? 'cursor-pointer hover:bg-slate-700/40' : ''}`}>{columns.map((c) => <td key={c.header} className={`px-4 py-3 ${c.className || ''}`}>{c.render(row)}</td>)}</tr>)}</tbody>
    </table>
  </div>
}
