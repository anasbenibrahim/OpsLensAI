import { api } from './axios'
import type { Application, ApplicationRequest, PageResponse } from '@/types/application.types'
export type ApplicationFilters = { page?: number; size?: number; search?: string; active?: boolean; sort?: string }
export const applicationsApi = {
  list: (params: ApplicationFilters = {}) => api.get<PageResponse<Application>>('/applications', { params }).then((r) => r.data),
  get: (id: string) => api.get<Application>(`/applications/${id}`).then((r) => r.data),
  create: (data: ApplicationRequest) => api.post<Application>('/applications', data).then((r) => r.data),
  update: (id: string, data: ApplicationRequest) => api.put<Application>(`/applications/${id}`, data).then((r) => r.data),
  toggle: (id: string) => api.patch<Application>(`/applications/${id}/toggle`).then((r) => r.data),
  remove: (id: string) => api.delete(`/applications/${id}`).then(() => undefined),
}
