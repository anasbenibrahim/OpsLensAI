export type Application = {
  id: number | string
  name: string
  healthUrl: string
  description?: string
  active: boolean
  owner: { id: number | string; email: string; fullName: string }
  createdAt: string
  updatedAt: string
}
export type ApplicationRequest = { name: string; healthUrl: string; description?: string }
export type PageResponse<T> = {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  first: boolean
  last: boolean
}
