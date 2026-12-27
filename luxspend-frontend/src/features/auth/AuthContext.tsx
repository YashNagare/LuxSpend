import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type PropsWithChildren,
} from 'react'
import {
  getCurrentUser,
  loginUser,
  logoutUser,
  refreshUser,
  registerUser,
  updateCurrentUser,
} from './authApi'
import type { AuthResponse, UserResponse } from './authTypes'
import { setAccessToken } from '../../services/apiClient'
import { AuthContext } from './authState'

export function AuthProvider({ children }: PropsWithChildren) {
  const [user, setUser] = useState<UserResponse | null>(null)
  const [isInitializing, setIsInitializing] = useState(true)

  useEffect(() => {
    let active = true

    refreshUser()
      .then(async (session) => {
        setAccessToken(session.accessToken)
        const profile = await getCurrentUser()
        if (active) setUser(profile)
      })
      .catch(() => {
        setAccessToken(null)
        if (active) setUser(null)
      })
      .finally(() => {
        if (active) setIsInitializing(false)
      })

    return () => {
      active = false
    }
  }, [])

  const establishSession = useCallback((session: AuthResponse) => {
    setAccessToken(session.accessToken)
    setUser(session.user)
  }, [])

  const login = useCallback(
    async (input: { email: string; password: string }) => {
      const session = await loginUser(input)
      establishSession(session)
      return session.user
    },
    [establishSession],
  )

  const register = useCallback(
    async (input: { email: string; displayName: string; password: string }) => {
      const session = await registerUser(input)
      establishSession(session)
      return session.user
    },
    [establishSession],
  )

  const logout = useCallback(async () => {
    try {
      await logoutUser()
    } finally {
      setAccessToken(null)
      setUser(null)
    }
  }, [])

  const updateProfile = useCallback(async (displayName: string) => {
    const profile = await updateCurrentUser(displayName)
    setUser(profile)
    return profile
  }, [])

  const value = useMemo(
    () => ({
      user,
      isAuthenticated: user !== null,
      isInitializing,
      login,
      register,
      logout,
      updateProfile,
    }),
    [user, isInitializing, login, register, logout, updateProfile],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

