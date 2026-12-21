export type HealthStatus = 'UP' | 'DOWN' | 'UNKNOWN'
export type ApplicationHealth = {
  applicationId: number | string
  applicationName: string
  currentStatus: HealthStatus
  lastCheckAt: string | null
  lastResponseTimeMs: number | null
  consecutiveFailures: number
  uptime24h: number
  totalChecks24h: number
  upChecks24h: number
}
export type HealthCheckResult = {
  id: number | string
  status: Exclude<HealthStatus, 'UNKNOWN'>
  httpStatus: number | null
  responseTimeMs: number | null
  errorMessage: string | null
  checkedAt: string
}
