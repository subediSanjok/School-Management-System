import React, { useEffect } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { getDefaultRouteForRole } from '../utils/rbac'
import '../styles/auth.css'

export function Error403Page() {
  const { user } = useAuth()
  const target = user ? getDefaultRouteForRole(user.role) : '/menu/pages/authentication/login'
  const label = user ? 'Go to Dashboard' : 'Sign in'

  useEffect(() => {
    document.body.classList.add('auth-bg')
    return () => document.body.classList.remove('auth-bg')
  }, [])

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-left" />
        <div className="auth-right">
          <h3 className="auth-title">403 — Access Denied</h3>
          <div className="auth-sub">Your account role does not have permission to view this page.</div>
          <Link className="primary-btn" to={target}>{label}</Link>
        </div>
      </div>
    </div>
  )
}
