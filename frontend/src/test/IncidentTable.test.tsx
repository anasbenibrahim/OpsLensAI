import { describe,it,expect,vi } from 'vitest'
import { render,screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { IncidentTable } from '@/components/incidents/IncidentTable'
const incident={id:1,applicationId:1,applicationName:'API',type:'DOWNTIME' as const,severity:'HIGH' as const,status:'OPEN' as const,message:'Down',detectedAt:'2026-12-21T20:00:00Z',acknowledgedAt:null,resolvedAt:null}
describe('IncidentTable',()=>{it('renders incident and acknowledge calls callback',async()=>{const acknowledge=vi.fn();const user=userEvent.setup();render(<IncidentTable incidents={[incident]} loading={false} onAcknowledge={acknowledge} onResolve={vi.fn()}/>);expect(screen.getByText('API')).toBeInTheDocument();await user.click(screen.getByRole('button',{name:'Acknowledge'}));expect(acknowledge).toHaveBeenCalledWith(incident)})})
