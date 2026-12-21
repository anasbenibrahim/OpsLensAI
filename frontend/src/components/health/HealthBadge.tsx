import type { HealthStatus } from '@/types/health.types'
import { Badge } from '@/components/ui/Badge'
export function HealthBadge({status}:{status:HealthStatus}) { return <Badge value={status}/> }
