import { api } from './axios'
import type { Incident, IncidentStatus, Severity } from '@/types/incident.types'
import type { PageResponse } from '@/types/application.types'
export type IncidentFilters = { page?: number; size?: number; status?: IncidentStatus; severity?: Severity; applicationId?: string; sort?: string }
export const incidentsApi = {
  list: (params: IncidentFilters = {}) => api.get<PageResponse<Incident>>('/incidents', { params }).then((r) => r.data),
  get: (id: string) => api.get<Incident>(`/incidents/${id}`).then((r) => r.data),
  acknowledge: (id: string) => api.patch<Incident>(`/incidents/${id}/acknowledge`).then((r) => r.data),
  resolve: (id: string) => api.patch<Incident>(`/incidents/${id}/resolve`).then((r) => r.data),
  forApplication: (id: string, page = 0, size = 20) =>
    api.get<PageResponse<Incident>>(`/applications/${id}/incidents`, { params: { page, size } }).then((r) => r.data),
}
