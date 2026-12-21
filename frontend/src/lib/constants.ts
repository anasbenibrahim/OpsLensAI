export const HEALTH_STATUS_COLORS = { UP: 'emerald', DOWN: 'red', UNKNOWN: 'slate' } as const
export const INCIDENT_STATUS_COLORS = { OPEN: 'amber', ACKNOWLEDGED: 'blue', RESOLVED: 'emerald' } as const
export const INCIDENT_SEVERITY_COLORS = { LOW: 'slate', MEDIUM: 'amber', HIGH: 'orange', CRITICAL: 'red' } as const
export const INCIDENT_TYPE_LABELS = { DOWNTIME: 'Downtime', TIMEOUT: 'Timeout', HTTP_ERROR: 'HTTP Error', SLOW_RESPONSE: 'Slow Response' } as const
