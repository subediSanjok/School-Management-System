import React, { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import '../styles/auth.css'

export function RegisterPage() {
  const navigate = useNavigate()
  const [username, setUsername] = useState('')
  const [email, setEmail] = useState('')
  const [role, setRole] = useState('STUDENT')
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [message, setMessage] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => { document.body.classList.add('auth-bg'); return () => document.body.classList.remove('auth-bg') }, [])

  const submit = async (e) => {
    e.preventDefault()
    setMessage(null)
    if (password !== confirm) {
      setMessage('Passwords do not match')
      return
    }

    setSubmitting(true)
    try {
      const res = await fetch((import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081') + '/api/auth/register', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username, email, password, role }),
      })
      const data = await res.json().catch(() => null)
      if (!res.ok) {
        if (data?.verificationPending) {
          navigate(`/menu/pages/authentication/email-verification?email=${encodeURIComponent(email.trim())}`, {
            state: { message: data.error },
          })
          return
        }
        const validationMessage = data?.fields ? Object.values(data.fields).join(' ') : null
        setMessage(validationMessage || data?.error || 'Registration failed')
        return
      }

      if (data?.emailVerificationRequired) {
        navigate(`/menu/pages/authentication/email-verification?email=${encodeURIComponent(email.trim())}`)
      } else {
        navigate('/menu/pages/authentication/login?registered=1')
      }
    } catch {
      setMessage('Network error. Please try again.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-left" />
        <div className="auth-right">
          <h3 className="auth-title">Create account</h3>
          <div className="auth-sub">Register a new account to access the system.</div>
          <form onSubmit={submit}>
            <div className="form-field"><input autoComplete="username" minLength={3} maxLength={50} required placeholder="Username" value={username} onChange={(e) => setUsername(e.target.value)} /></div>
            <div className="form-field"><input type="email" autoComplete="email" maxLength={254} required placeholder="Email" value={email} onChange={(e) => setEmail(e.target.value)} /></div>
            <div className="form-field">
              <select aria-label="Account role" value={role} onChange={(e) => setRole(e.target.value)} required>
                <option value="STUDENT">Student</option>
                <option value="TEACHER">Teacher</option>
                <option value="PARENT">Parent</option>
              </select>
            </div>
            <div className="form-field"><input type="password" autoComplete="new-password" minLength={8} maxLength={72} required placeholder="Password" value={password} onChange={(e) => setPassword(e.target.value)} /></div>
            <div className="form-field"><input type="password" autoComplete="new-password" minLength={8} maxLength={72} required placeholder="Confirm password" value={confirm} onChange={(e) => setConfirm(e.target.value)} /></div>
            {message && <div style={{ color: '#0f172a', marginBottom: 8 }}>{message}</div>}
            <button type="submit" className="primary-btn" disabled={submitting}>
              {submitting ? 'Creating account...' : 'Create account'}
            </button>
          </form>
          <div className="center small" style={{ marginTop: 12 }}>
            Already registered? <a href="/menu/pages/authentication/login" className="link">Sign in</a>
          </div>
        </div>
      </div>
    </div>
  )
}
