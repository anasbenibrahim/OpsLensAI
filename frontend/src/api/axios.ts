import axios, { AxiosError } from 'axios'

export class ApiError extends Error {
  code: string
  constructor(message: string, code = 'INTERNAL_ERROR') {
    super(message)
    this.name = 'ApiError'
    this.code = code
  }
}

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  headers: { 'Content-Type': 'application/json' },
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('opslens.token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(
  (response) => response,
  (error: AxiosError<{ code?: string; message?: string }>) => {
    if (error.response?.status === 401) {
      localStorage.removeItem('opslens.token')
      localStorage.removeItem('opslens.user')
      if (window.location.pathname !== '/login') window.location.assign('/login')
    }
    const data = error.response?.data
    return Promise.reject(new ApiError(data?.message || error.message || 'Request failed', data?.code || 'INTERNAL_ERROR'))
  },
)
