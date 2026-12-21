import { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { authApi } from '../services/hospitalApi'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => localStorage.getItem('mediintel_token'))
  const [user, setUser] = useState(() => {
    const raw = localStorage.getItem('mediintel_user')
    try {
      return raw ? JSON.parse(raw) : null
    } catch {
      return null
    }
  })
  const [loading, setLoading] = useState(() => Boolean(localStorage.getItem('mediintel_token')))

  const persistSession = useCallback((authData) => {
    localStorage.setItem('mediintel_token', authData.token)
    localStorage.setItem('mediintel_user', JSON.stringify(authData.user))
    setToken(authData.token)
    setUser(authData.user)
  }, [])

  const clearSession = useCallback(() => {
    localStorage.removeItem('mediintel_token')
    localStorage.removeItem('mediintel_user')
    setToken(null)
    setUser(null)
  }, [])

  useEffect(() => {
    if (!token) {
      setLoading(false)
      return
    }
    authApi
      .me()
      .then((meUser) => {
        localStorage.setItem('mediintel_user', JSON.stringify(meUser))
        setUser(meUser)
      })
      .catch(() => clearSession())
      .finally(() => setLoading(false))
  }, [token, clearSession])

  const login = async (credentials) => {
    const authData = await authApi.login(credentials)
    persistSession(authData)
    return authData.user
  }

  const register = async (payload) => {
    const authData = await authApi.register(payload)
    persistSession(authData)
    return authData.user
  }

  const logout = async () => {
    try {
      if (token) {
        await authApi.logout()
      }
    } catch {
      // Clear local session even if server token already expired
    } finally {
      clearSession()
    }
  }

  const refreshUser = async () => {
    if (!token) return null
    const meUser = await authApi.me()
    localStorage.setItem('mediintel_user', JSON.stringify(meUser))
    setUser(meUser)
    return meUser
  }

  return (
    <AuthContext.Provider value={{ token, user, loading, login, register, logout, refreshUser }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider')
  return ctx
}
