import { describe,it,expect,vi } from 'vitest'
import { render,screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { RegisterPage } from '@/pages/RegisterPage'
const register=vi.hoisted(()=>vi.fn().mockRejectedValue(Object.assign(new Error('Email already exists'),{code:'EMAIL_EXISTS'})))
vi.mock('@/contexts/AuthContext',()=>({useAuth:()=>({register})}))
vi.mock('sonner',()=>({toast:{error:vi.fn()}}))
describe('RegisterPage',()=>{it('shows EMAIL_EXISTS under email',async()=>{const user=userEvent.setup();render(<MemoryRouter><RegisterPage/></MemoryRouter>);await user.type(screen.getByLabelText('Full name'),'Test User');await user.type(screen.getByLabelText('Email'),'dev@opslens.ai');await user.type(screen.getByLabelText('Password'),'Password1');await user.click(screen.getByRole('button',{name:/create account/i}));expect(await screen.findByText(/email already exists/i)).toBeInTheDocument()})})
