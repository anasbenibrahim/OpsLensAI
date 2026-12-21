import { createContext, useContext, useEffect, useState, type ReactNode } from 'react'
import { authApi } from '@/api/auth.api'
import type { LoginRequest, RegisterRequest, User } from '@/types/auth.types'

type AuthContextType = {
  user: User | null
  token: string | null
  isAuthenticated: boolean
  isAdmin: boolean
  login: (data: LoginRequest) => Promise<void>
  register: (data: RegisterRequest) => Promise<void>
  logout: () => void
  loading: boolean
}
const AuthContext = createContext<AuthContextType | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(() => {
    const saved = localStorage.getItem('opslens.user')
    return saved ? (JSON.parse(saved) as User) : null
  })
  const [token, setToken] = useState<string | null>(() => localStorage.getItem('opslens.token'))
  const [loading, setLoading] = useState(true)
  useEffect(() => setLoading(false), [])

  const applyAuth = (accessToken: string, nextUser: User) => {
    localStorage.setItem('opslens.token', accessToken)
    localStorage.setItem('opslens.user', JSON.stringify(nextUser))
    setToken(accessToken)
    setUser(nextUser)
  }
  const login = async (data: LoginRequest) => {
    const response = await authApi.login(data)
    applyAuth(response.accessToken, response.user)
  }
  const register = async (data: RegisterRequest) => {
    const response = await authApi.register(data)
    applyAuth(response.accessToken, response.user)
  }
  const logout = () => {
    localStorage.removeItem('opslens.token')
    localStorage.removeItem('opslens.user')
    setToken(null)
    setUser(null)
  }
  return (
    <AuthContext.Provider value={{ user, token, isAuthenticated: Boolean(token && user), isAdmin: Boolean(user?.roles.includes('ADMIN')), login, register, logout, loading }}>
      {children}
    </AuthContext.Provider>
  )
}
export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used within AuthProvider')
  return context
}
