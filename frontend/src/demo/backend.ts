import type {
  Alarm,
  DashboardSummary,
  FleetStream,
  Session,
  TrackPoint,
  TrackResponse,
  Vehicle,
} from '../types'
import { decodeJt808Hex, sampleJt808Hex } from './jt808'
import { createSeedAlarms, createSeedVehicles } from './seed'

const TENANT_ID = 'demo-park'
const HOUR_MS = 60 * 60 * 1000
const SHANGHAI_OFFSET_MS = 8 * HOUR_MS
const TRACK_WINDOW_MS = 6 * 60 * 1000
const VEHICLE_ORDER = [
  'SWEEPER',
  'FIRE_TRUCK',
  'FORKLIFT',
  'ENGINEERING',
  'PATROL',
  'PASSENGER_BUS',
  'DANGEROUS_GOODS',
] as const
const GEOFENCE_NAME = '高空作业禁行区'

function round(value: number, digits: number): number {
  const factor = 10 ** digits
  return Math.round(value * factor) / factor
}

function clamp(value: number, min: number, max: number): number {
  return Math.min(max, Math.max(min, value))
}

function clone<T>(value: T): T {
  return JSON.parse(JSON.stringify(value)) as T
}

function hash(value: string): number {
  let result = 2166136261
  for (let index = 0; index < value.length; index += 1) {
    result ^= value.charCodeAt(index)
    result = Math.imul(result, 16777619)
  }
  return result >>> 0
}

function distanceKm(lat1: number, lng1: number, lat2: number, lng2: number): number {
  const radius = 6371
  const deltaLat = ((lat2 - lat1) * Math.PI) / 180
  const deltaLng = ((lng2 - lng1) * Math.PI) / 180
  const a =
    Math.sin(deltaLat / 2) ** 2 +
    Math.cos((lat1 * Math.PI) / 180) *
      Math.cos((lat2 * Math.PI) / 180) *
      Math.sin(deltaLng / 2) ** 2
  return radius * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
}

function bearing(lat1: number, lng1: number, lat2: number, lng2: number): number {
  const startLat = (lat1 * Math.PI) / 180
  const endLat = (lat2 * Math.PI) / 180
  const deltaLng = ((lng2 - lng1) * Math.PI) / 180
  const y = Math.sin(deltaLng) * Math.cos(endLat)
  const x =
    Math.cos(startLat) * Math.sin(endLat) -
    Math.sin(startLat) * Math.cos(endLat) * Math.cos(deltaLng)
  return ((Math.atan2(y, x) * 180) / Math.PI + 360) % 360
}

class DemoFleetStream implements FleetStream {
  onopen: ((event: Event) => void) | null = null
  onerror: ((event: Event) => void) | null = null

  private readonly listeners = new Map<string, Set<(event: MessageEvent<string>) => void>>()
  private closed = false
  private readonly openTimer: number

  constructor(private readonly backend: DemoBackend) {
    this.backend.registerStream(this)
    this.openTimer = window.setTimeout(() => {
      if (this.closed) return
      this.onopen?.(new Event('open'))
      this.emit('connected', { status: 'connected' })
    }, 120)
  }

  addEventListener(type: string, listener: (event: MessageEvent<string>) => void): void {
    const listeners = this.listeners.get(type) ?? new Set<(event: MessageEvent<string>) => void>()
    listeners.add(listener)
    this.listeners.set(type, listeners)
  }

  emit(type: string, payload: unknown): void {
    if (this.closed) return
    const event = new MessageEvent<string>(type, { data: JSON.stringify(payload) })
    this.listeners.get(type)?.forEach((listener) => listener(event))
  }

  close(): void {
    if (this.closed) return
    this.closed = true
    window.clearTimeout(this.openTimer)
    this.backend.unregisterStream(this)
  }
}

export class DemoBackend {
  private readonly fleet: Vehicle[]
  private readonly alarmList: Alarm[]
  private readonly streams = new Set<DemoFleetStream>()
  private tickTimer: number | null = null
  private heartbeatTimer: number | null = null

  constructor() {
    const now = new Date()
    this.fleet = createSeedVehicles(now)
    this.alarmList = createSeedAlarms(this.fleet, now)
  }

  async login(tenantId: string, username: string, password: string): Promise<Session> {
    if (tenantId !== TENANT_ID || username !== 'admin' || password !== 'demo123') {
      throw new Error('用户名或密码错误')
    }
    return {
      accessToken: 'beidou-static-demo-token',
      tokenType: 'Bearer',
      expiresAt: new Date(Date.now() + 8 * HOUR_MS).toISOString(),
      displayName: '平台管理员',
      tenantId: TENANT_ID,
      roles: ['FLEET_ADMIN', 'DISPATCHER'],
    }
  }

  async dashboard(): Promise<DashboardSummary> {
    return this.summary()
  }

  async listVehicles(): Promise<Vehicle[]> {
    return this.sortedVehicles().map(clone)
  }

  async listAlarms(): Promise<Alarm[]> {
    return this.sortedAlarms().map(clone)
  }

  async acknowledgeAlarm(id: string): Promise<Alarm> {
    const alarm = this.findAlarm(id)
    if (alarm.status === 'OPEN') {
      alarm.status = 'ACKNOWLEDGED'
      alarm.assignee = 'admin'
      alarm.handledAt = new Date().toISOString()
    }
    return clone(alarm)
  }

  async resolveAlarm(id: string): Promise<Alarm> {
    const alarm = this.findAlarm(id)
    alarm.status = 'RESOLVED'
    alarm.assignee = 'admin'
    alarm.handledAt = new Date().toISOString()
    return clone(alarm)
  }

  async bindTerminal(vehicleId: string, terminalId: string): Promise<Vehicle> {
    const vehicle = this.fleet.find((item) => item.id === vehicleId)
    if (!vehicle) {
      throw new Error('车辆不存在')
    }
    const normalized = (terminalId ?? '').trim().toUpperCase()
    if (normalized && !/^[0-9A-F]{12}$/.test(normalized)) {
      throw new Error('北斗终端号必须为 12 位十六进制')
    }
    if (
      normalized &&
      this.fleet.some((item) => item.id !== vehicleId && item.terminalId === normalized)
    ) {
      throw new Error('该终端已绑定其他车辆')
    }
    vehicle.terminalId = normalized || null
    return clone(vehicle)
  }

  async tick(): Promise<{ status: string; message: string }> {
    this.advanceVehicles()
    return { status: 'OK', message: '车辆位置已更新' }
  }

  async sampleFrame(): Promise<{ hex: string }> {
    return { hex: sampleJt808Hex() }
  }

  async decodeFrame(hex: string): Promise<ReturnType<typeof decodeJt808Hex>> {
    return decodeJt808Hex(hex)
  }

  async track(vehicleId: string, from: string, to: string): Promise<TrackResponse> {
    const fromMs = new Date(from).getTime()
    const toMs = new Date(to).getTime()
    if (!Number.isFinite(fromMs) || !Number.isFinite(toMs)) {
      throw new Error('开始时间和结束时间不能为空')
    }
    if (fromMs >= toMs) {
      throw new Error('开始时间必须早于结束时间')
    }
    if (toMs - fromMs > 24 * HOUR_MS) {
      throw new Error('单次轨迹查询最长为 24 小时')
    }
    const vehicle = this.fleet.find((item) => item.id === vehicleId)
    if (!vehicle) {
      throw new Error('车辆不存在')
    }

    const effectiveTo = Math.min(toMs, Date.now())
    const startMs = Math.max(fromMs, effectiveTo - TRACK_WINDOW_MS)
    if (effectiveTo <= startMs) {
      return {
        vehicle: clone(vehicle),
        from,
        to,
        distanceKm: 0,
        pointCount: 0,
        points: [],
      }
    }

    const count = clamp(Math.floor((effectiveTo - startMs) / 5000) + 1, 2, 120)
    const seed = hash(vehicle.id)
    const phase = ((seed % 360) * Math.PI) / 180
    const latAmplitude = 0.0018 + ((seed >> 3) % 5) * 0.0002
    const lngAmplitude = 0.0028 + ((seed >> 5) % 5) * 0.0003
    const points: TrackPoint[] = []
    const step = (effectiveTo - startMs) / (count - 1)

    for (let index = 0; index < count; index += 1) {
      const progress = index / (count - 1)
      const angle = phase + progress * Math.PI * 1.6
      const latitude = clamp(
        vehicle.latitude + Math.sin(angle) * latAmplitude,
        30.879,
        30.935,
      )
      const longitude = clamp(
        vehicle.longitude + Math.cos(angle) * lngAmplitude,
        121.866,
        121.938,
      )
      const speed = round(
        clamp(20 + 9 * Math.sin(angle * 2.1) + 7 * Math.sin(angle * 5.3), 6, 58),
        1,
      )
      points.push({
        id: `${vehicle.id}-pt-${index}`,
        latitude: round(latitude, 7),
        longitude: round(longitude, 7),
        speedKph: speed,
        directionDegrees: 0,
        reportedAt: new Date(startMs + index * step).toISOString(),
      })
    }

    for (let index = 0; index < points.length; index += 1) {
      const previous = points[Math.max(0, index - 1)]
      const next = points[Math.min(points.length - 1, index + 1)]
      points[index].directionDegrees =
        round(
          bearing(previous.latitude, previous.longitude, next.latitude, next.longitude),
          1,
        ) % 360
    }

    let totalKm = 0
    for (let index = 1; index < points.length; index += 1) {
      totalKm += distanceKm(
        points[index - 1].latitude,
        points[index - 1].longitude,
        points[index].latitude,
        points[index].longitude,
      )
    }

    return {
      vehicle: clone(vehicle),
      from,
      to,
      distanceKm: round(totalKm, 3),
      pointCount: points.length,
      points,
    }
  }

  openFleetStream(): FleetStream {
    return new DemoFleetStream(this)
  }

  registerStream(stream: DemoFleetStream): void {
    this.streams.add(stream)
    this.startTimers()
  }

  unregisterStream(stream: DemoFleetStream): void {
    this.streams.delete(stream)
    if (this.streams.size === 0) {
      this.stopTimers()
    }
  }

  private startTimers(): void {
    if (this.tickTimer !== null) return
    this.tickTimer = window.setInterval(() => this.advanceVehicles(), 5000)
    this.heartbeatTimer = window.setInterval(() => {
      this.streams.forEach((stream) => {
        stream.emit('heartbeat', { at: new Date().toISOString() })
      })
    }, 15000)
  }

  private stopTimers(): void {
    if (this.tickTimer !== null) {
      window.clearInterval(this.tickTimer)
      this.tickTimer = null
    }
    if (this.heartbeatTimer !== null) {
      window.clearInterval(this.heartbeatTimer)
      this.heartbeatTimer = null
    }
  }

  private advanceVehicles(): void {
    const changed: Vehicle[] = []
    const created: Alarm[] = []
    for (const vehicle of this.fleet) {
      if (vehicle.status !== 'ONLINE') continue
      vehicle.latitude = round(
        clamp(vehicle.latitude + (Math.random() - 0.5) * 0.0007, 30.879, 30.935),
        7,
      )
      vehicle.longitude = round(
        clamp(vehicle.longitude + (Math.random() - 0.5) * 0.0009, 121.866, 121.938),
        7,
      )
      vehicle.speedKph = round(8 + Math.random() * 44, 2)
      vehicle.lastSeenAt = new Date().toISOString()
      changed.push(vehicle)
      if (
        this.inGeofence(vehicle) &&
        !this.alarmList.some(
          (alarm) =>
            alarm.vehicleId === vehicle.id &&
            alarm.type === 'GEOFENCE' &&
            alarm.status !== 'RESOLVED',
        )
      ) {
        const now = new Date()
        vehicle.riskLevel = 'HIGH'
        const alarm: Alarm = {
          id: crypto.randomUUID(),
          vehicleId: vehicle.id,
          vehiclePlate: vehicle.plateNo,
          vehicleName: vehicle.vehicleName,
          type: 'GEOFENCE',
          level: 'HIGH',
          status: 'OPEN',
          summary: `车辆进入${GEOFENCE_NAME}`,
          occurredAt: now.toISOString(),
          assignee: null,
          handledAt: null,
        }
        this.alarmList.unshift(alarm)
        created.push(alarm)
      }
      if (
        vehicle.speedKph > 45 &&
        Math.random() < 0.08 &&
        !this.alarmList.some(
          (alarm) =>
            alarm.vehicleId === vehicle.id &&
            alarm.type === 'SPEEDING' &&
            alarm.status !== 'RESOLVED',
        )
      ) {
        const now = new Date()
        vehicle.riskLevel = 'HIGH'
        const alarm: Alarm = {
          id: crypto.randomUUID(),
          vehicleId: vehicle.id,
          vehiclePlate: vehicle.plateNo,
          vehicleName: vehicle.vehicleName,
          type: 'SPEEDING',
          level: 'HIGH',
          status: 'OPEN',
          summary: `车辆速度 ${vehicle.speedKph} km/h，超过园区限速`,
          occurredAt: now.toISOString(),
          assignee: null,
          handledAt: null,
        }
        this.alarmList.unshift(alarm)
        created.push(alarm)
      }
    }
    this.streams.forEach((stream) => {
      changed.forEach((vehicle) => stream.emit('vehicle-position', clone(vehicle)))
      created.forEach((alarm) => stream.emit('alarm-created', clone(alarm)))
    })
  }

  private inGeofence(vehicle: Vehicle): boolean {
    return (
      vehicle.latitude >= 30.895 &&
      vehicle.latitude <= 30.9 &&
      vehicle.longitude >= 121.88 &&
      vehicle.longitude <= 121.888
    )
  }

  private summary(): DashboardSummary {
    const totalVehicles = this.fleet.length
    const onlineVehicles = this.fleet.filter(
      (vehicle) => vehicle.status === 'ONLINE' || vehicle.status === 'IDLE',
    ).length
    const activeAlarms = this.alarmList.filter((alarm) => alarm.status !== 'RESOLVED').length
    const criticalAlarms = this.alarmList.filter(
      (alarm) => alarm.level === 'CRITICAL' && alarm.status !== 'RESOLVED',
    ).length
    const regulatedTerminals = this.fleet.filter(
      (vehicle) => vehicle.edition === 'REGULATED',
    ).length
    return {
      totalVehicles,
      onlineVehicles,
      onlineRate: round((onlineVehicles * 100) / Math.max(totalVehicles, 1), 1),
      activeAlarms,
      criticalAlarms,
      regulatedTerminals,
      alarmTrend: this.alarmTrend(),
      vehicleDistribution: VEHICLE_ORDER.map((type) => ({
        type,
        count: this.fleet.filter((vehicle) => vehicle.vehicleType === type).length,
      })).filter((item) => item.count > 0),
    }
  }

  private alarmTrend(): DashboardSummary['alarmTrend'] {
    const currentHour = new Date(Date.now() + SHANGHAI_OFFSET_MS)
    currentHour.setUTCMinutes(0, 0, 0)
    const labels: string[] = []
    for (let index = 12; index >= 0; index -= 1) {
      const hour = new Date(currentHour.getTime() - index * HOUR_MS)
      labels.push(`${String(hour.getUTCHours()).padStart(2, '0')}:00`)
    }
    const counts = new Map(labels.map((label) => [label, 0]))
    const since = Date.now() - 12 * HOUR_MS
    for (const alarm of this.alarmList) {
      const occurredAt = new Date(alarm.occurredAt).getTime()
      if (occurredAt < since) continue
      const hour = new Date(occurredAt + SHANGHAI_OFFSET_MS)
      const label = `${String(hour.getUTCHours()).padStart(2, '0')}:00`
      if (counts.has(label)) {
        counts.set(label, (counts.get(label) ?? 0) + 1)
      }
    }
    return labels.map((hour) => ({ hour, count: counts.get(hour) ?? 0 }))
  }

  private sortedVehicles(): Vehicle[] {
    return [...this.fleet].sort((left, right) => left.plateNo.localeCompare(right.plateNo, 'zh-CN'))
  }

  private sortedAlarms(): Alarm[] {
    return [...this.alarmList].sort(
      (left, right) =>
        new Date(right.occurredAt).getTime() - new Date(left.occurredAt).getTime(),
    )
  }

  private findAlarm(id: string): Alarm {
    const alarm = this.alarmList.find((item) => item.id === id)
    if (!alarm) {
      throw new Error('告警不存在')
    }
    return alarm
  }
}

let demoBackend: DemoBackend | null = null

export function getDemoBackend(): DemoBackend {
  if (!demoBackend) {
    demoBackend = new DemoBackend()
  }
  return demoBackend
}
