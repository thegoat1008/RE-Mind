// Signup / login calls to the backend /api/auth (community server, port 8081 in community mode).
const base = '/api/auth'
const storageKey = 'remind-auth-v1'

export class AuthError extends Error {
  constructor(message, status, code, retryAfterSeconds) {
    super(message)
    this.status = status
    this.code = code
    this.retryAfterSeconds = retryAfterSeconds
  }
}

async function request(path, { body, token, method = body ? 'POST' : 'GET' } = {}) {
  let response
  try {
    response = await fetch(base + path, {
      method,
      headers: { ...(body ? { 'Content-Type': 'application/json' } : {}), ...(token ? { Authorization: `Bearer ${token}` } : {}) },
      body: body ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw new AuthError('회원 서버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요.', 0, 'NETWORK')
  }
  if (response.status === 204) return null
  const data = await response.json().catch(() => null)
  if (!response.ok) {
    if (!data?.code) throw new AuthError('회원 서버에 연결하지 못했어요. 서버가 켜져 있는지 확인해 주세요.', response.status, 'UNAVAILABLE')
    throw new AuthError(data.message, response.status, data.code, data.retryAfterSeconds ?? undefined)
  }
  return data
}

export const startSignup = (name, email, password, privacyAgreed) =>
  request('/signup', { body: { name, email, password, privacyAgreed } })
export const resendCode = (email) => request('/signup/resend', { body: { email } })
export const verifySignup = (email, code) => request('/signup/verify', { body: { email, code } })
export const login = (email, password) => request('/login', { body: { email, password } })
export const fetchMe = (token) => request('/me', { token })
export const logout = (token) => request('/logout', { method: 'POST', token })

/** { token, user: { id, name, email } } or null. */
export function loadSession() {
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey) || 'null')
    return saved?.token && saved?.user ? saved : null
  } catch { return null }
}

export function saveSession(session) {
  try {
    if (session) localStorage.setItem(storageKey, JSON.stringify(session))
    else localStorage.removeItem(storageKey)
  } catch { /* Stay logged in for this tab only when storage is blocked. */ }
}
