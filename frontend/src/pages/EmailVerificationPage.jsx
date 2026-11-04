import React, { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router-dom'
import '../styles/auth.css'

export function EmailVerificationPage() {
  const location = useLocation()
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token')
  const [email, setEmail] = useState(searchParams.get('email') || '')
  const [message, setMessage] = useState(location.state?.message || null)
  const [verified, setVerified] = useState(false)
  const [verifying, setVerifying] = useState(Boolean(token))
  const [resending, setResending] = useState(false)
  const verificationRequest = useRef(null)

  useEffect(() => { document.body.classList.add('auth-bg'); return () => document.body.classList.remove('auth-bg') }, [])

  useEffect(() => {
    if (!token) return

    let active = true
    setVerifying(true)
    if (verificationRequest.current?.token !== token) {
      verificationRequest.current = {
        token,
        promise: fetch((import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081') + '/api/auth/verify-email', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ token }),
        }).then(async (res) => ({
          ok: res.ok,
          data: await res.json().catch(() => null),
        })),
      }
    }

    verificationRequest.current.promise
      .then(({ ok, data }) => {
        if (!active) return
        if (ok) {
          setVerified(true)
          setMessage(data?.message || 'Email verified. You can now sign in.')
        } else {
          setMessage(data?.error || 'This verification link is invalid or expired.')
        }
      })
      .catch(() => {
        if (active) setMessage('Could not verify your email. Please try again.')
      })
      .finally(() => {
        if (active) setVerifying(false)
      })

    return () => { active = false }
  }, [token])

  const resend = async () => {
    setMessage(null)
    setResending(true)
    try {
      const res = await fetch((import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081') + '/api/auth/resend-verification', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email }),
      })
      const data = await res.json().catch(() => null)
      setMessage(res.ok
        ? data?.message || 'If the account is unverified and the resend cooldown has passed, a verification email will be sent.'
        : data?.error || 'Could not resend the verification email.')
    } catch {
      setMessage('Network error. Please try again.')
    } finally {
      setResending(false)
    }
  }

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-left" />
        <div className="auth-right">
          <h3 className="auth-title">Verify your email</h3>
          <div className="auth-sub">
            {verifying
              ? 'Verifying your email address...'
              : verified
                ? 'Your account is ready.'
                : 'Check your inbox for the verification link. You can request another below.'}
          </div>
          {message && <div style={{ color: '#0f172a', marginBottom: 8 }}>{message}</div>}
          {verified ? (
            <div style={{ marginTop: 12 }}>
              <Link className="primary-btn" to="/menu/pages/authentication/login?verified=1">Continue to sign in</Link>
            </div>
          ) : (
            <form onSubmit={(event) => { event.preventDefault(); resend() }}>
              <div className="form-field">
                <input
                  type="email"
                  autoComplete="email"
                  required
                  placeholder="Email address"
                  value={email}
                  onChange={(event) => setEmail(event.target.value)}
                />
              </div>
              <button className="primary-btn" type="submit" disabled={resending || verifying}>
                {resending ? 'Sending...' : 'Resend verification email'}
              </button>
            </form>
          )}
          <div className="center small" style={{ marginTop: 12 }}>Back to <a href="/menu/pages/authentication/login" className="link">Sign in</a></div>
        </div>
      </div>
    </div>
  )
}
