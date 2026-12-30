const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081'

function authHeaders(extra = {}) {
  const headers = { ...extra }
  const token = localStorage.getItem('token')
  if (token) {
    headers.Authorization = `Bearer ${token}`
  }
  return headers
}

async function parseErrorMessage(response) {
  const text = await response.text().catch(() => '')
  if (text) {
    try {
      const data = JSON.parse(text)
      if (data?.fields && typeof data.fields === 'object') {
        const fieldMessages = Object.values(data.fields).filter(Boolean).join(' ')
        if (fieldMessages) return fieldMessages
      }
      if (data?.error) return String(data.error)
      if (data?.message) return String(data.message)
    } catch {
      return text
    }
  }
  return `Request failed with status ${response.status}`
}

function handleUnauthorized(path, status) {
  if (status === 401 && !path.startsWith('/api/auth/')) {
    window.dispatchEvent(new CustomEvent('sms:unauthorized'))
  }
}

export async function getJson(path) {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    headers: authHeaders(),
  })
  if (!response.ok) {
    handleUnauthorized(path, response.status)
    const error = new Error(await parseErrorMessage(response))
    error.status = response.status
    throw error
  }
  return response.json()
}

async function requestJson(path, method, body) {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    method,
    headers: authHeaders(body === undefined ? {} : { 'Content-Type': 'application/json' }),
    body: body === undefined ? undefined : JSON.stringify(body),
  })

  if (!response.ok) {
    handleUnauthorized(path, response.status)
    const error = new Error(await parseErrorMessage(response))
    error.status = response.status
    throw error
  }

  const text = await response.text()
  if (!text) {
    return null
  }

  return JSON.parse(text)
}

export function postJson(path, body) {
  return requestJson(path, 'POST', body)
}

export function putJson(path, body) {
  return requestJson(path, 'PUT', body)
}

export function deleteJson(path) {
  return requestJson(path, 'DELETE')
}
