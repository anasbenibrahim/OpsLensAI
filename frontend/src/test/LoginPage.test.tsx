import { describe,it,expect,vi } from 'vitest'
import { render,screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { LoginPage } from '@/pages/LoginPage'
const login=vi.hoisted(()=>vi.fn().mockResolvedValue(undefined))
vi.mock('@/contexts/AuthContext',()=>({useAuth:()=>({login})}))
vi.mock('sonner',()=>({toast:{error:vi.fn()}}))
describe('LoginPage',()=>{it('renders form, validates email, and submits',async()=>{const user=userEvent.setup();render(<MemoryRouter><LoginPage/></MemoryRouter>);expect(screen.getByRole('heading',{name:/sign in/i})).toBeInTheDocument();await user.click(screen.getByRole('button',{name:/sign in/i}));expect(await screen.findByText(/valid email/i)).toBeInTheDocument();await user.type(screen.getByLabelText('Email'),'dev@opslens.ai');await user.type(screen.getByLabelText('Password'),'DevPass@123');await user.click(screen.getByRole('button',{name:/sign in/i}));expect(login).toHaveBeenCalledWith({email:'dev@opslens.ai',password:'DevPass@123'})})})
