import { useCallback, useEffect, useState } from 'react'
import { applicationsApi } from '@/api/applications.api'
import type { Application, ApplicationRequest } from '@/types/application.types'
import { ApiError } from '@/api/axios'

export function useApplications() {
  const [applications, setApplications] = useState<Application[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)
  const [filters, setFiltersState] = useState<{ search: string; active: boolean | undefined }>({ search: '', active: undefined })
  const refresh = useCallback(async () => {
    setLoading(true); setError(null)
    try {
      const data = await applicationsApi.list({ page, size: 20, search: filters.search || undefined, active: filters.active, sort: 'createdAt,desc' })
      setApplications(data.content); setTotalPages(data.totalPages); setTotalElements(data.totalElements)
    } catch (e) { setError(e instanceof ApiError ? e.message : 'Failed to load applications') }
    finally { setLoading(false) }
  }, [page, filters])
  useEffect(() => { void refresh() }, [refresh])
  const setFilters = (next: { search: string; active: boolean | undefined }) => { setPage(0); setFiltersState(next) }
  const create = async (data: ApplicationRequest) => { const created = await applicationsApi.create(data); await refresh(); return created }
  const update = async (id: string, data: ApplicationRequest) => { const updated = await applicationsApi.update(id, data); await refresh(); return updated }
  const remove = async (id: string) => { await applicationsApi.remove(id); await refresh() }
  const toggle = async (id: string) => { const updated = await applicationsApi.toggle(id); setApplications((rows) => rows.map((row) => row.id === updated.id ? updated : row)); return updated }
  return { applications, loading, error, page, totalPages, totalElements, filters, setFilters, refresh, create, update, delete: remove, toggle, goToPage: setPage, nextPage: () => setPage((p) => Math.min(p + 1, totalPages - 1)), prevPage: () => setPage((p) => Math.max(p - 1, 0)) }
}
