import { useCallback, useEffect, useState } from 'react'
import { healthApi } from '@/api/health.api'
import type { ApplicationHealth, HealthCheckResult } from '@/types/health.types'
import type { PageResponse } from '@/types/application.types'
import { ApiError } from '@/api/axios'

export function useHealth(applicationId: string) {
  const [health, setHealth] = useState<ApplicationHealth | null>(null)
  const [history, setHistory] = useState<PageResponse<HealthCheckResult> | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [historyPage, setHistoryPage] = useState(0)
  const refresh = useCallback(async () => {
    setLoading(true); setError(null)
    try {
      const [nextHealth, nextHistory] = await Promise.all([healthApi.get(applicationId), healthApi.history(applicationId, historyPage)])
      setHealth(nextHealth); setHistory(nextHistory)
    } catch (e) { setError(e instanceof ApiError ? e.message : 'Failed to load health') }
    finally { setLoading(false) }
  }, [applicationId, historyPage])
  useEffect(() => { void refresh() }, [refresh])
  const checkNow = async () => { await healthApi.check(applicationId); await refresh() }
  return { health, history, loading, error, refresh, checkNow, historyPage, goToHistoryPage: setHistoryPage }
}
