import { createContext, useContext } from 'react'
import type { UserResponse } from './authTypes'

export interface AuthContextValue {
  user: UserResponse | null
  isAuthenticated: boolean
  isInitializing: boolean
  login: (input: { email: string; password: string }) => Promise<UserResponse>
  register: (input: {
    email: string
    displayName: string
  password: string
  }) => Promise<UserResponse>
  logout: () => Promise<void>
  updateProfile: (displayName: string) => Promise<UserResponse>
}

export const AuthContext = createContext<AuthContextValue | null>(null)

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider')
  }
  return context
}
