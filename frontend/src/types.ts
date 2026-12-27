export type VehicleStatus = 'ONLINE' | 'IDLE' | 'OFFLINE' | 'MAINTENANCE'
export type ServiceEdition = 'PARK' | 'REGULATED'
export type RiskLevel = 'NORMAL' | 'WATCH' | 'HIGH'
export type AlarmLevel = 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW'
export type AlarmStatus = 'OPEN' | 'ACKNOWLEDGED' | 'RESOLVED'

export interface Vehicle {
  id: string
  plateNo: string
  vehicleName: string
  vehicleType: string
  terminalId: string | null
  edition: ServiceEdition
  status: VehicleStatus
  driverName: string | null
  latitude: number
  longitude: number
  speedKph: number
  lastSeenAt: string | null
  riskLevel: RiskLevel
  online: boolean
}

export interface Alarm {
  id: string
  vehicleId: string
  vehiclePlate: string
  vehicleName: string
  type: string
  level: AlarmLevel
  status: AlarmStatus
  summary: string
  occurredAt: string
  assignee: string | null
  handledAt: string | null
}

export interface DashboardSummary {
  totalVehicles: number
  onlineVehicles: number
  onlineRate: number
  activeAlarms: number
  criticalAlarms: number
  regulatedTerminals: number
  alarmTrend: Array<{ hour: string; count: number }>
  vehicleDistribution: Array<{ type: string; count: number }>
}

export interface Session {
  accessToken: string
  tokenType: string
  expiresAt: string
  displayName: string
  tenantId: string
  roles: string[]
}

export interface DecodeResult {
  messageId: number
  messageIdHex: string
  terminalId: string
  serialNumber: number
  bodyLength: number
  bodyHex: string
  location: {
    alarmFlags: number
    statusFlags: number
    latitude: number
    longitude: number
    altitudeMeters: number
    speedKph: number
    directionDegrees: number
    reportedAt: string
    positioned: boolean
    alarmBits: string[]
  } | null
}

export interface TrackPoint {
  id: string
  latitude: number
  longitude: number
  speedKph: number
  directionDegrees: number
  reportedAt: string
}

export interface TrackResponse {
  vehicle: Vehicle
  from: string
  to: string
  distanceKm: number
  pointCount: number
  downsampled: boolean
  samplingStride: number
  rawPointCount: number
  points: TrackPoint[]
}

export type StreamStatus = 'connecting' | 'connected' | 'reconnecting'

export interface FleetStream {
  onopen: ((event: Event) => void) | null
  onerror: ((event: Event) => void) | null
  addEventListener(type: string, listener: (event: MessageEvent<string>) => void): void
  close(): void
}
