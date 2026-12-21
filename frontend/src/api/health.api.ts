import { api } from './axios'
import type { ApplicationHealth, HealthCheckResult } from '@/types/health.types'
import type { PageResponse } from '@/types/application.types'
export const healthApi = {
  get: (id: string) => api.get<ApplicationHealth>(`/applications/${id}/health`).then((r) => r.data),
  history: (id: string, page = 0, size = 50) =>
    api.get<PageResponse<HealthCheckResult>>(`/applications/${id}/health/history`, { params: { page, size, sort: 'checkedAt,desc' } }).then((r) => r.data),
  check: (id: string) => api.post<HealthCheckResult>(`/applications/${id}/health/check`).then((r) => r.data),
}
