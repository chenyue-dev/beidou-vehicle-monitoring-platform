import type { Alarm, DashboardSummary, DecodeResult, Session, TrackResponse, Vehicle } from '../types'

const sessionKey = 'beidou-fleet-session'
const apiBase = (import.meta.env.VITE_API_BASE || '').replace(/\/+$/, '')

export class ApiError extends Error {
  status: number

  constructor(message: string, status: number) {
    super(message)
    this.status = status
  }
}

function token(): string | null {
  const raw = localStorage.getItem(sessionKey)
  if (!raw) return null
  try {
    return (JSON.parse(raw) as Session).accessToken
  } catch {
    return null
  }
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers)
  headers.set('Content-Type', 'application/json')
  const accessToken = token()
  if (accessToken) headers.set('Authorization', `Bearer ${accessToken}`)

  const response = await fetch(`${apiBase}${path}`, { ...options, headers })
  if (response.status === 401) {
    localStorage.removeItem(sessionKey)
    if (!location.pathname.includes('/login')) {
      location.assign(`${import.meta.env.BASE_URL}login`)
    }
  }
  if (!response.ok) {
    let message = `请求失败 (${response.status})`
    try {
      const problem = await response.json()
      message = problem.detail || problem.message || problem.title || message
    } catch {
      // The status code is enough when the server has no JSON body.
    }
    throw new ApiError(message, response.status)
  }
  return response.json() as Promise<T>
}

export const api = {
  login(tenantId: string, username: string, password: string) {
    return request<Session>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ tenantId, username, password }),
    })
  },
  dashboard() {
    return request<DashboardSummary>('/api/dashboard/summary')
  },
  vehicles() {
    return request<Vehicle[]>('/api/vehicles')
  },
  track(vehicleId: string, from: string, to: string) {
    const query = new URLSearchParams({ from, to })
    return request<TrackResponse>(`/api/vehicles/${encodeURIComponent(vehicleId)}/track?${query}`)
  },
  streamUrl() {
    const accessToken = token()
    const streamPath = `${apiBase}/api/stream/fleet`
    return accessToken
      ? `${streamPath}?access_token=${encodeURIComponent(accessToken)}`
      : streamPath
  },
  alarms() {
    return request<Alarm[]>('/api/alarms')
  },
  acknowledgeAlarm(id: string) {
    return request<Alarm>(`/api/alarms/${id}/acknowledge`, { method: 'POST' })
  },
  resolveAlarm(id: string) {
    return request<Alarm>(`/api/alarms/${id}/resolve`, { method: 'POST' })
  },
  tick() {
    return request<{ status: string; message: string }>('/api/simulation/tick', { method: 'POST' })
  },
  sampleFrame() {
    return request<{ hex: string }>('/api/protocol/sample')
  },
  decodeFrame(hex: string) {
    return request<DecodeResult>('/api/protocol/decode', {
      method: 'POST',
      body: JSON.stringify({ hex }),
    })
  },
}

export { sessionKey }
