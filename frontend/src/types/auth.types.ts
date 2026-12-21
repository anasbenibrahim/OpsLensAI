export type User = { id: number | string; email: string; fullName: string; roles: string[] }
export type AuthResponse = { accessToken: string; tokenType: 'Bearer'; expiresIn: number; user: User }
export type LoginRequest = { email: string; password: string }
export type RegisterRequest = { email: string; password: string; fullName: string }
