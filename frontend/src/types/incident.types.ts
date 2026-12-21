export type IncidentType = 'DOWNTIME' | 'TIMEOUT' | 'HTTP_ERROR' | 'SLOW_RESPONSE'
export type Severity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'
export type IncidentStatus = 'OPEN' | 'ACKNOWLEDGED' | 'RESOLVED'
export type Incident = {
  id: number | string
  applicationId: number | string
  applicationName: string
  type: IncidentType
  severity: Severity
  status: IncidentStatus
  message: string
  detectedAt: string
  acknowledgedAt: string | null
  resolvedAt: string | null
}
