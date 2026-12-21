import { describe,it,expect,vi } from 'vitest'
import { render,screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ApplicationForm } from '@/components/applications/ApplicationForm'
describe('ApplicationForm',()=>{it('validates required fields and submits valid form',async()=>{const submit=vi.fn().mockResolvedValue(undefined);const user=userEvent.setup();render(<ApplicationForm onSubmit={submit} onCancel={vi.fn()}/>);await user.click(screen.getByRole('button',{name:/create application/i}));expect(await screen.findByText('Name is required')).toBeInTheDocument();await user.type(screen.getByLabelText('Application name'),'API');await user.type(screen.getByLabelText('Health URL'),'https://example.com/health');await user.click(screen.getByRole('button',{name:/create application/i}));expect(submit).toHaveBeenCalledWith({name:'API',healthUrl:'https://example.com/health',description:''})})})
