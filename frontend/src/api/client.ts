import { isDemoMode } from '../config'
import { getDemoBackend } from '../demo/backend'
import type {
  Alarm,
  AlarmSettings,
  AlarmSettingsUpdate,
  AuditLog,
  DashboardSummary,
  DecodeResult,
  DemoDrillKind,
  FleetStream,
  Session,
  TrackResponse,
  Vehicle,
} from '../types'

const sessionKey = 'beidou-fleet-session'
const apiBase = (import.meta.env.VITE_API_BASE || '').replace(/\/+$/, '')
const demo = isDemoMode ? getDemoBackend() : null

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
    if (demo) return demo.login(tenantId, username, password)
    return request<Session>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ tenantId, username, password }),
    })
  },
  dashboard() {
    if (demo) return demo.dashboard()
    return request<DashboardSummary>('/api/dashboard/summary')
  },
  vehicles() {
    if (demo) return demo.listVehicles()
    return request<Vehicle[]>('/api/vehicles')
  },
  track(vehicleId: string, from: string, to: string) {
    if (demo) return demo.track(vehicleId, from, to)
    const query = new URLSearchParams({ from, to })
    return request<TrackResponse>(`/api/vehicles/${encodeURIComponent(vehicleId)}/track?${query}`)
  },
  alarms() {
    if (demo) return demo.listAlarms()
    return request<Alarm[]>('/api/alarms')
  },
  acknowledgeAlarm(id: string, note?: string) {
    if (demo) return demo.acknowledgeAlarm(id, note)
    return request<Alarm>(`/api/alarms/${encodeURIComponent(id)}/acknowledge`, {
      method: 'POST',
      body: JSON.stringify({ note: note ?? null }),
    })
  },
  resolveAlarm(id: string, note?: string) {
    if (demo) return demo.resolveAlarm(id, note)
    return request<Alarm>(`/api/alarms/${encodeURIComponent(id)}/resolve`, {
      method: 'POST',
      body: JSON.stringify({ note: note ?? null }),
    })
  },
  auditLogs() {
    if (demo) return demo.auditLogs()
    return request<AuditLog[]>('/api/audit-logs')
  },
  alarmSettings() {
    if (demo) return demo.alarmSettings()
    return request<AlarmSettings>('/api/alarm-settings')
  },
  updateAlarmSettings(settings: AlarmSettingsUpdate) {
    if (demo) return demo.updateAlarmSettings(settings)
    return request<AlarmSettings>('/api/alarm-settings', {
      method: 'PUT',
      body: JSON.stringify(settings),
    })
  },
  simulateDrill(kind: DemoDrillKind, vehicleId: string) {
    if (demo) return demo.simulateDrill(kind, vehicleId)
    return Promise.reject(new Error('报警演练仅支持在线浏览器演示模式'))
  },
  bindTerminal(vehicleId: string, terminalId: string) {
    if (demo) return demo.bindTerminal(vehicleId, terminalId)
    return request<Vehicle>(`/api/vehicles/${encodeURIComponent(vehicleId)}/terminal`, {
      method: 'PATCH',
      body: JSON.stringify({ terminalId }),
    })
  },
  tick() {
    if (demo) return demo.tick()
    return request<{ status: string; message: string }>('/api/simulation/tick', { method: 'POST' })
  },
  sampleFrame() {
    if (demo) return demo.sampleFrame()
    return request<{ hex: string }>('/api/protocol/sample')
  },
  decodeFrame(hex: string) {
    if (demo) return demo.decodeFrame(hex)
    return request<DecodeResult>('/api/protocol/decode', {
      method: 'POST',
      body: JSON.stringify({ hex }),
    })
  },
  openFleetStream(): FleetStream {
    if (demo) return demo.openFleetStream()
    const accessToken = token()
    const streamPath = `${apiBase}/api/stream/fleet`
    const url = accessToken
      ? `${streamPath}?access_token=${encodeURIComponent(accessToken)}`
      : streamPath
    return new EventSource(url) as unknown as FleetStream
  },
}

export { sessionKey }
