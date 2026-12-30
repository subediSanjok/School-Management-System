import React, { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { getJson } from '../api'
import { getDefaultRouteForRole, normalizeRole } from '../utils/rbac'

export const AuthContext = createContext(null)

function readStoredUser() {
  const token = localStorage.getItem('token')
  const username = localStorage.getItem('username')
  const role = normalizeRole(localStorage.getItem('role'))
  if (!token || !username || !role) {
    return null
  }
  return { username, role }
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(readStoredUser)
  const navigate = useNavigate()

  const logout = useCallback(() => {
    localStorage.removeItem('token')
    localStorage.removeItem('username')
    localStorage.removeItem('role')
    setUser(null)
    navigate('/menu/pages/authentication/login', { replace: true })
  }, [navigate])

  const login = useCallback(({ token, username, role }) => {
    const normalizedRole = normalizeRole(role)
    localStorage.setItem('token', token)
    localStorage.setItem('username', username)
    localStorage.setItem('role', normalizedRole)
    setUser({ username, role: normalizedRole })
    navigate(getDefaultRouteForRole(normalizedRole), { replace: true })
  }, [navigate])

  useEffect(() => {
    const handleUnauthorized = () => {
      logout()
    }
    window.addEventListener('sms:unauthorized', handleUnauthorized)
    return () => window.removeEventListener('sms:unauthorized', handleUnauthorized)
  }, [logout])

  useEffect(() => {
    const token = localStorage.getItem('token')
    if (!token) {
      return undefined
    }

    let active = true
    getJson('/api/auth/me')
      .then((data) => {
        if (!active || !data) return
        const normalizedRole = normalizeRole(data.role)
        localStorage.setItem('username', data.username)
        localStorage.setItem('role', normalizedRole)
        setUser({
          username: data.username,
          role: normalizedRole,
          email: data.email,
        })
      })
      .catch((error) => {
        if (!active) return
        if (error?.status === 401 || error?.status === 403) {
          logout()
        }
      })

    return () => {
      active = false
    }
  }, [logout])

  return (
    <AuthContext.Provider value={{ user, login, logout }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  return useContext(AuthContext)
}
