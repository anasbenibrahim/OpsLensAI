import { useCallback, useEffect, useState } from 'react'
import { incidentsApi } from '@/api/incidents.api'
import type { Incident, IncidentStatus, Severity } from '@/types/incident.types'
import { ApiError } from '@/api/axios'

export function useIncidents() {
  const [incidents, setIncidents] = useState<Incident[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)
  const [filters, setFiltersState] = useState<{ status?: IncidentStatus; severity?: Severity; applicationId?: string }>({})
  const refresh = useCallback(async () => {
    setLoading(true); setError(null)
    try {
      const data = await incidentsApi.list({ page, size: 20, ...filters, sort: 'detectedAt,desc' })
      setIncidents(data.content); setTotalPages(data.totalPages); setTotalElements(data.totalElements)
    } catch (e) { setError(e instanceof ApiError ? e.message : 'Failed to load incidents') }
    finally { setLoading(false) }
  }, [page, filters])
  useEffect(() => { void refresh() }, [refresh])
  const setFilters = (next: { status?: IncidentStatus; severity?: Severity; applicationId?: string }) => { setPage(0); setFiltersState(next) }
  const acknowledge = async (id: string) => { const updated = await incidentsApi.acknowledge(id); setIncidents((rows) => rows.map((row) => row.id === updated.id ? updated : row)); return updated }
  const resolve = async (id: string) => { const updated = await incidentsApi.resolve(id); setIncidents((rows) => rows.map((row) => row.id === updated.id ? updated : row)); return updated }
  return { incidents, loading, error, page, totalPages, totalElements, filters, setFilters, refresh, acknowledge, resolve, goToPage: setPage }
}
