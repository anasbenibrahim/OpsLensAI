import { describe,it,expect,vi,beforeEach } from 'vitest'
import { render,screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AuthProvider,useAuth } from '@/contexts/AuthContext'
vi.mock('@/api/auth.api',()=>({authApi:{login:vi.fn().mockResolvedValue({accessToken:'token',tokenType:'Bearer',expiresIn:3600,user:{id:1,email:'dev@opslens.ai',fullName:'Dev',roles:['USER']}}),register:vi.fn()}}))
function Harness(){const a=useAuth();return <><span>{a.isAuthenticated?'authenticated':'guest'}</span><button onClick={()=>void a.login({email:'dev@opslens.ai',password:'DevPass@123'})}>login</button><button onClick={a.logout}>logout</button></>}
describe('AuthContext',()=>{beforeEach(()=>localStorage.clear());it('persists token and logout clears it',async()=>{const user=userEvent.setup();render(<AuthProvider><Harness/></AuthProvider>);await user.click(screen.getByText('login'));expect(await screen.findByText('authenticated')).toBeInTheDocument();expect(localStorage.getItem('opslens.token')).toBe('token');await user.click(screen.getByText('logout'));expect(localStorage.getItem('opslens.token')).toBeNull();expect(screen.getByText('guest')).toBeInTheDocument()})})
