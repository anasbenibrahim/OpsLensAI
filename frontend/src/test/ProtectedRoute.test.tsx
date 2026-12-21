import { describe,it,expect,vi } from 'vitest'
import { render,screen } from '@testing-library/react'
import { MemoryRouter,Routes,Route } from 'react-router-dom'
import { ProtectedRoute } from '@/routes/ProtectedRoute'
vi.mock('@/contexts/AuthContext',()=>({useAuth:()=>({isAuthenticated:false,loading:false})}))
describe('ProtectedRoute',()=>{it('redirects unauthenticated users to login',()=>{render(<MemoryRouter initialEntries={['/dashboard']}><Routes><Route element={<ProtectedRoute/>}><Route path="/dashboard" element={<div>Dashboard</div>}/></Route><Route path="/login" element={<div>Login page</div>}/></Routes></MemoryRouter>);expect(screen.getByText('Login page')).toBeInTheDocument()})})
