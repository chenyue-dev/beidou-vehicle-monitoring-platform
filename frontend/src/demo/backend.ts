import type {
  Alarm,
  AlarmLevel,
  AlarmSettings,
  AlarmSettingsUpdate,
  AlarmStatus,
  AuditLog,
  DashboardSummary,
  DemoDrillKind,
  FleetStream,
  Session,
  TrackPoint,
  TrackResponse,
  Vehicle,
} from '../types'
import { decodeJt808Hex, sampleJt808Hex } from './jt808'
import {
  getVehicleAssignment,
  vehicleRoutePosition,
} from './routes'
import { createSeedAlarms, createSeedVehicles } from './seed'

const TENANT_ID = 'demo-park'
const HOUR_MS = 60 * 60 * 1000
const SHANGHAI_OFFSET_MS = 8 * HOUR_MS
const DEMO_TRACK_WINDOW_MS = 10 * 60 * 1000
const DEMO_TRACK_STEP_MS = 5000
const MAX_DEMO_TRACK_POINTS = 121
const VEHICLE_ORDER = [
  'SWEEPER',
  'FIRE_TRUCK',
  'FORKLIFT',
  'ENGINEERING',
  'PATROL',
  'PASSENGER_BUS',
  'DANGEROUS_GOODS',
] as const
const DEFAULT_ALARM_SETTINGS: AlarmSettingsUpdate = {
  speedingThresholdKph: 40,
  offlineThresholdMinutes: 10,
  parkingSpeedThresholdKph: 1,
  parkingTimeoutMinutes: 10,
  fatigueSpeedThresholdKph: 5,
  fatigueDrivingLimitMinutes: 240,
  geofenceEnabled: true,
  geofenceName: '高空作业禁行区',
  geofenceMinLatitude: 30.895,
  geofenceMaxLatitude: 30.9,
  geofenceMinLongitude: 121.88,
  geofenceMaxLongitude: 121.888,
}

const DRILL_TERMINAL_ALARMS: Record<
  Exclude<DemoDrillKind, 'offline'>,
  { bit: string; type: string; level: AlarmLevel }
> = {
  terminal_sos: { bit: '紧急报警', type: 'EMERGENCY_SOS', level: 'CRITICAL' },
  terminal_speeding: { bit: '超速报警', type: 'SPEEDING', level: 'HIGH' },
  terminal_danger: { bit: '危险预警', type: 'DANGER_WARNING', level: 'HIGH' },
  terminal_device_fault: { bit: 'GNSS 模块故障', type: 'DEVICE_FAULT', level: 'MEDIUM' },
}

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
  private readonly auditList: AuditLog[] = []
  private readonly parkedSince = new Map<string, number>()
  private readonly drivingSince = new Map<string, number>()
  private readonly referenceMs: number
  private readonly streams = new Set<DemoFleetStream>()
  private tickTimer: number | null = null
  private heartbeatTimer: number | null = null
  private settings: AlarmSettings
  private activeUsername = 'admin'
  private activeRoles: string[] = ['FLEET_ADMIN', 'DISPATCHER']

  constructor() {
    const now = new Date()
    this.referenceMs = now.getTime()
    this.fleet = createSeedVehicles(now)
    this.alarmList = createSeedAlarms(this.fleet, now)
    this.settings = {
      ...DEFAULT_ALARM_SETTINGS,
      updatedBy: null,
      updatedAt: null,
      version: 0,
    }
    this.initializeRoutePositions()
  }

  private initializeRoutePositions(): void {
    for (const vehicle of this.fleet) {
      const position = vehicleRoutePosition(vehicle.id, this.referenceMs, this.referenceMs)
      if (!position) continue
      vehicle.latitude = round(position.latitude, 7)
      vehicle.longitude = round(position.longitude, 7)
      const assignment = getVehicleAssignment(vehicle.id)
      vehicle.speedKph =
        vehicle.status === 'ONLINE' && assignment?.speedKph ? assignment.speedKph : 0
    }
  }

  async login(tenantId: string, username: string, password: string): Promise<Session> {
    const account =
      username === 'admin'
        ? { displayName: '平台管理员', roles: ['FLEET_ADMIN', 'DISPATCHER'] }
        : username === 'safety'
          ? { displayName: '安全员', roles: ['SAFETY_OFFICER'] }
          : null
    if (tenantId !== TENANT_ID || !account || password !== 'demo123') {
      throw new Error('用户名或密码错误')
    }
    this.activeUsername = username
    this.activeRoles = account.roles
    return {
      accessToken: `beidou-static-demo-token-${username}`,
      tokenType: 'Bearer',
      expiresAt: new Date(Date.now() + 8 * HOUR_MS).toISOString(),
      displayName: account.displayName,
      tenantId: TENANT_ID,
      roles: [...account.roles],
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

  async auditLogs(): Promise<AuditLog[]> {
    return [...this.auditList]
      .sort((left, right) => new Date(right.createdAt).getTime() - new Date(left.createdAt).getTime())
      .slice(0, 100)
      .map(clone)
  }

  async alarmSettings(): Promise<AlarmSettings> {
    return clone(this.settings)
  }

  async updateAlarmSettings(input: AlarmSettingsUpdate): Promise<AlarmSettings> {
    if (!this.activeRoles.includes('FLEET_ADMIN')) {
      throw new Error('仅平台管理员可修改报警规则')
    }
    const values = validateAlarmSettings(input)
    const now = new Date().toISOString()
    this.settings = {
      ...values,
      updatedBy: this.activeUsername,
      updatedAt: now,
      version: this.settings.version + 1,
    }
    this.recordAudit(
      'ALARM_SETTINGS_UPDATE',
      'ALARM_SETTINGS',
      TENANT_ID,
      `更新报警规则：超速 ${values.speedingThresholdKph} km/h，离线 ${values.offlineThresholdMinutes} 分钟，停车 ${values.parkingTimeoutMinutes} 分钟，疲劳 ${values.fatigueDrivingLimitMinutes} 分钟，围栏 ${values.geofenceEnabled ? `启用（${values.geofenceName}）` : '停用'}`,
      now,
    )
    return clone(this.settings)
  }

  async simulateDrill(kind: DemoDrillKind, vehicleId: string): Promise<Alarm> {
    if (!this.activeRoles.includes('FLEET_ADMIN')) {
      throw new Error('仅平台管理员可执行报警演练')
    }
    const vehicle = this.fleet.find((item) => item.id === vehicleId)
    if (!vehicle) {
      throw new Error('车辆不存在')
    }
    const nowMs = Date.now()
    const now = new Date(nowMs).toISOString()
    if (kind === 'offline') {
      return this.simulateOfflineDrill(vehicle, nowMs, now)
    }
    return this.simulateTerminalDrill(vehicle, DRILL_TERMINAL_ALARMS[kind], now)
  }

  async acknowledgeAlarm(id: string, note?: string): Promise<Alarm> {
    const alarm = this.findAlarm(id)
    if (alarm.status !== 'RESOLVED') {
      const now = new Date().toISOString()
      alarm.status = 'ACKNOWLEDGED'
      alarm.assignee = this.activeUsername
      alarm.handledAt = now
      this.applyHandlingNote(alarm, note)
      this.recordAudit(
        'ALARM_ACKNOWLEDGE',
        'ALARM',
        alarm.id,
        `报警状态变更为 ACKNOWLEDGED${alarm.handlingNote ? `；备注：${alarm.handlingNote}` : ''}`,
        now,
      )
    }
    return clone(alarm)
  }

  async resolveAlarm(id: string, note?: string): Promise<Alarm> {
    const alarm = this.findAlarm(id)
    const now = new Date().toISOString()
    alarm.status = 'RESOLVED'
    alarm.assignee = this.activeUsername
    alarm.handledAt = now
    this.applyHandlingNote(alarm, note)
    this.recordAudit(
      'ALARM_RESOLVE',
      'ALARM',
      alarm.id,
      `报警状态变更为 RESOLVED${alarm.handlingNote ? `；备注：${alarm.handlingNote}` : ''}`,
      now,
    )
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
    return { status: 'OK', message: '车辆位置已更新，报警规则已重新评估' }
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
    const startMs = Math.max(fromMs, effectiveTo - DEMO_TRACK_WINDOW_MS)
    if (effectiveTo <= startMs) {
      return {
        vehicle: clone(vehicle),
        from,
        to,
        distanceKm: 0,
        pointCount: 0,
        downsampled: false,
        samplingStride: 1,
        rawPointCount: 0,
        points: [],
      }
    }

    const count = clamp(
      Math.floor((effectiveTo - startMs) / DEMO_TRACK_STEP_MS) + 1,
      2,
      MAX_DEMO_TRACK_POINTS,
    )
    const assignment = getVehicleAssignment(vehicle.id)
    const points: TrackPoint[] = []
    const speedKph = round(assignment?.speedKph ?? 0, 1)

    for (let index = 0; index < count; index += 1) {
      const timeMs = Math.round(startMs + ((effectiveTo - startMs) * index) / (count - 1))
      const position = vehicleRoutePosition(vehicle.id, timeMs, this.referenceMs)
      if (!position) {
        throw new Error('车辆未配置演示路线')
      }
      points.push({
        id: `${vehicle.id}-pt-${index}`,
        latitude: round(position.latitude, 7),
        longitude: round(position.longitude, 7),
        speedKph,
        directionDegrees: round(position.directionDegrees, 1) % 360,
        reportedAt: new Date(timeMs).toISOString(),
      })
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
      from: points[0]?.reportedAt ?? from,
      to: points[points.length - 1]?.reportedAt ?? to,
      distanceKm: round(totalKm, 3),
      pointCount: points.length,
      downsampled: false,
      samplingStride: 1,
      rawPointCount: points.length,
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
    const nowMs = Date.now()
    const nowIso = new Date(nowMs).toISOString()
    const settings = this.settings
    for (const vehicle of this.fleet) {
      if (vehicle.status === 'IDLE') {
        vehicle.lastSeenAt = nowIso
        changed.push(vehicle)
        this.evaluateRules(vehicle, settings, nowMs, created)
        continue
      }
      if (vehicle.status !== 'ONLINE') continue
      const position = vehicleRoutePosition(vehicle.id, nowMs, this.referenceMs)
      if (!position) continue
      vehicle.latitude = round(position.latitude, 7)
      vehicle.longitude = round(position.longitude, 7)
      vehicle.speedKph = round(getVehicleAssignment(vehicle.id)?.speedKph ?? 0, 1)
      vehicle.lastSeenAt = nowIso
      changed.push(vehicle)
      this.evaluateRules(vehicle, settings, nowMs, created)
    }
    this.streams.forEach((stream) => {
      changed.forEach((vehicle) => stream.emit('vehicle-position', clone(vehicle)))
      created.forEach((alarm) => stream.emit('alarm-created', clone(alarm)))
    })
  }

  private evaluateRules(
    vehicle: Vehicle,
    settings: AlarmSettings,
    nowMs: number,
    created: Alarm[],
  ): void {
    const occurredAt = new Date(nowMs).toISOString()
    if (
      settings.geofenceEnabled &&
      this.inGeofence(vehicle, settings) &&
      this.addAlarmIfAbsent(
        vehicle,
        'GEOFENCE',
        'HIGH',
        `车辆进入${settings.geofenceName}`,
        occurredAt,
        created,
      )
    ) {
      this.raiseRisk(vehicle, 'HIGH')
    }
    if (
      vehicle.speedKph > settings.speedingThresholdKph &&
      this.addAlarmIfAbsent(
        vehicle,
        'SPEEDING',
        'HIGH',
        `车辆速度 ${vehicle.speedKph} km/h，超过阈值 ${settings.speedingThresholdKph} km/h`,
        occurredAt,
        created,
      )
    ) {
      this.raiseRisk(vehicle, 'HIGH')
    }
    if (vehicle.speedKph <= settings.parkingSpeedThresholdKph) {
      const parkedSince = this.parkedSince.get(vehicle.id) ?? nowMs
      this.parkedSince.set(vehicle.id, parkedSince)
      if (
        nowMs - parkedSince >= settings.parkingTimeoutMinutes * 60_000 &&
        this.addAlarmIfAbsent(
          vehicle,
          'PARKING_TIMEOUT',
          'MEDIUM',
          `车辆静止超过 ${settings.parkingTimeoutMinutes} 分钟`,
          occurredAt,
          created,
        )
      ) {
        this.raiseRisk(vehicle, 'WATCH')
      }
    } else {
      this.parkedSince.delete(vehicle.id)
    }
    if (vehicle.speedKph > settings.fatigueSpeedThresholdKph) {
      const drivingSince = this.drivingSince.get(vehicle.id) ?? nowMs
      this.drivingSince.set(vehicle.id, drivingSince)
      if (
        nowMs - drivingSince >= settings.fatigueDrivingLimitMinutes * 60_000 &&
        this.addAlarmIfAbsent(
          vehicle,
          'FATIGUE',
          'HIGH',
          `连续驾驶超过 ${settings.fatigueDrivingLimitMinutes} 分钟`,
          occurredAt,
          created,
        )
      ) {
        this.raiseRisk(vehicle, 'HIGH')
      }
    } else {
      this.drivingSince.delete(vehicle.id)
    }
  }

  private addAlarmIfAbsent(
    vehicle: Vehicle,
    type: string,
    level: AlarmLevel,
    summary: string,
    occurredAt: string,
    created: Alarm[],
  ): boolean {
    if (
      this.alarmList.some(
        (alarm) =>
          alarm.vehicleId === vehicle.id &&
          alarm.type === type &&
          alarm.status !== 'RESOLVED',
      )
    ) {
      return false
    }
    const alarm: Alarm = {
      id: crypto.randomUUID(),
      vehicleId: vehicle.id,
      vehiclePlate: vehicle.plateNo,
      vehicleName: vehicle.vehicleName,
      type,
      level,
      status: 'OPEN',
      summary,
      occurredAt,
      assignee: null,
      handledAt: null,
      source: 'PLATFORM_RULE',
      handlingNote: null,
    }
    this.alarmList.unshift(alarm)
    created.push(alarm)
    return true
  }

  private raiseRisk(vehicle: Vehicle, level: Vehicle['riskLevel']): void {
    const order = { NORMAL: 0, WATCH: 1, HIGH: 2 }
    if (order[level] > order[vehicle.riskLevel]) {
      vehicle.riskLevel = level
    }
  }

  private inGeofence(vehicle: Vehicle, settings: AlarmSettings): boolean {
    return (
      vehicle.latitude >= settings.geofenceMinLatitude &&
      vehicle.latitude <= settings.geofenceMaxLatitude &&
      vehicle.longitude >= settings.geofenceMinLongitude &&
      vehicle.longitude <= settings.geofenceMaxLongitude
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
    const levels: Record<AlarmLevel, number> = { CRITICAL: 0, HIGH: 1, MEDIUM: 2, LOW: 3 }
    const statuses: Record<AlarmStatus, number> = { OPEN: 0, ACKNOWLEDGED: 1, RESOLVED: 2 }
    return [...this.alarmList]
      .sort((left, right) => {
        const resolvedDiff = Number(left.status === 'RESOLVED') - Number(right.status === 'RESOLVED')
        if (resolvedDiff !== 0) return resolvedDiff
        const levelDiff = levels[left.level] - levels[right.level]
        if (levelDiff !== 0) return levelDiff
        const statusDiff = statuses[left.status] - statuses[right.status]
        if (statusDiff !== 0) return statusDiff
        return new Date(right.occurredAt).getTime() - new Date(left.occurredAt).getTime()
      })
      .slice(0, 100)
  }

  private findAlarm(id: string): Alarm {
    const alarm = this.alarmList.find((item) => item.id === id)
    if (!alarm) {
      throw new Error('告警不存在')
    }
    return alarm
  }

  private simulateTerminalDrill(
    vehicle: Vehicle,
    spec: { bit: string; type: string; level: AlarmLevel },
    occurredAt: string,
  ): Alarm {
    if (
      this.alarmList.some(
        (alarm) =>
          alarm.vehicleId === vehicle.id &&
          alarm.type === spec.type &&
          alarm.status !== 'RESOLVED',
      )
    ) {
      throw new Error(`该车辆已有未闭环的“${spec.bit}”报警，请先处置或更换车辆`)
    }
    this.raiseRisk(vehicle, spec.level === 'MEDIUM' || spec.level === 'LOW' ? 'WATCH' : 'HIGH')
    const alarm: Alarm = {
      id: crypto.randomUUID(),
      vehicleId: vehicle.id,
      vehiclePlate: vehicle.plateNo,
      vehicleName: vehicle.vehicleName,
      type: spec.type,
      level: spec.level,
      status: 'OPEN',
      summary: `终端主动上报：${spec.bit}（演练模拟）`,
      occurredAt,
      assignee: null,
      handledAt: null,
      source: 'TERMINAL_REPORT',
      handlingNote: null,
    }
    this.alarmList.unshift(alarm)
    this.recordAudit(
      'DEMO_ALARM_SIMULATED',
      'ALARM',
      alarm.id,
      `演练模拟终端报警：${spec.bit}（${vehicle.plateNo}）`,
      occurredAt,
    )
    this.streams.forEach((stream) => {
      stream.emit('alarm-created', clone(alarm))
      stream.emit('vehicle-position', clone(vehicle))
    })
    return clone(alarm)
  }

  private simulateOfflineDrill(vehicle: Vehicle, nowMs: number, occurredAt: string): Alarm {
    if (vehicle.status !== 'ONLINE' && vehicle.status !== 'IDLE') {
      throw new Error('仅在线或待机车辆可模拟设备离线')
    }
    if (
      this.alarmList.some(
        (alarm) =>
          alarm.vehicleId === vehicle.id &&
          alarm.type === 'DEVICE_OFFLINE' &&
          alarm.status !== 'RESOLVED',
      )
    ) {
      throw new Error('该车辆已有未闭环的设备离线报警，请先处置或更换车辆')
    }
    const offlineMinutes = this.settings.offlineThresholdMinutes
    vehicle.status = 'OFFLINE'
    vehicle.online = false
    vehicle.speedKph = 0
    vehicle.lastSeenAt = new Date(nowMs - (offlineMinutes + 1) * 60_000).toISOString()
    this.parkedSince.delete(vehicle.id)
    this.drivingSince.delete(vehicle.id)
    const alarm: Alarm = {
      id: crypto.randomUUID(),
      vehicleId: vehicle.id,
      vehiclePlate: vehicle.plateNo,
      vehicleName: vehicle.vehicleName,
      type: 'DEVICE_OFFLINE',
      level: 'MEDIUM',
      status: 'OPEN',
      summary: `车载终端离线超过 ${offlineMinutes} 分钟（演练模拟）`,
      occurredAt,
      assignee: null,
      handledAt: null,
      source: 'PLATFORM_RULE',
      handlingNote: null,
    }
    this.alarmList.unshift(alarm)
    this.recordAudit(
      'DEMO_ALARM_SIMULATED',
      'ALARM',
      alarm.id,
      `演练模拟设备离线：${vehicle.plateNo}（模拟离线超过 ${offlineMinutes} 分钟）`,
      occurredAt,
    )
    this.streams.forEach((stream) => {
      stream.emit('alarm-created', clone(alarm))
      stream.emit('vehicle-position', clone(vehicle))
    })
    return clone(alarm)
  }

  private applyHandlingNote(alarm: Alarm, note?: string): void {
    if (note === undefined) return
    const trimmed = note.trim()
    if (trimmed) {
      alarm.handlingNote = trimmed.slice(0, 500)
    }
  }

  private recordAudit(
    action: string,
    targetType: string,
    targetId: string,
    detail: string,
    createdAt: string,
  ): void {
    this.auditList.unshift({
      id: crypto.randomUUID(),
      actor: this.activeUsername,
      action,
      targetType,
      targetId,
      detail,
      createdAt,
    })
  }
}

function validateAlarmSettings(input: AlarmSettingsUpdate): AlarmSettingsUpdate {
  const values = {
    ...input,
    geofenceName: (input.geofenceName ?? '').trim(),
  }
  const requireFinite = (value: number, label: string) => {
    if (!Number.isFinite(value)) throw new Error(`${label}必须为有效数字`)
  }
  requireFinite(values.speedingThresholdKph, '超速阈值')
  requireFinite(values.offlineThresholdMinutes, '离线阈值')
  requireFinite(values.parkingSpeedThresholdKph, '停车速度阈值')
  requireFinite(values.parkingTimeoutMinutes, '停车时长阈值')
  requireFinite(values.fatigueSpeedThresholdKph, '疲劳速度阈值')
  requireFinite(values.fatigueDrivingLimitMinutes, '连续驾驶时长阈值')
  requireFinite(values.geofenceMinLatitude, '围栏最小纬度')
  requireFinite(values.geofenceMaxLatitude, '围栏最大纬度')
  requireFinite(values.geofenceMinLongitude, '围栏最小经度')
  requireFinite(values.geofenceMaxLongitude, '围栏最大经度')
  if (values.speedingThresholdKph < 1 || values.speedingThresholdKph > 200) {
    throw new Error('超速阈值需在 1–200 km/h 之间')
  }
  if (values.offlineThresholdMinutes < 1 || values.offlineThresholdMinutes > 1440) {
    throw new Error('离线阈值需在 1–1440 分钟之间')
  }
  if (values.parkingSpeedThresholdKph < 0 || values.parkingSpeedThresholdKph > 50) {
    throw new Error('停车速度阈值需在 0–50 km/h 之间')
  }
  if (values.parkingTimeoutMinutes < 1 || values.parkingTimeoutMinutes > 1440) {
    throw new Error('停车时长阈值需在 1–1440 分钟之间')
  }
  if (values.fatigueSpeedThresholdKph < 0 || values.fatigueSpeedThresholdKph > 100) {
    throw new Error('疲劳判定速度阈值需在 0–100 km/h 之间')
  }
  if (values.fatigueDrivingLimitMinutes < 1 || values.fatigueDrivingLimitMinutes > 1440) {
    throw new Error('连续驾驶时长阈值需在 1–1440 分钟之间')
  }
  if (!values.geofenceName || values.geofenceName.length > 60) {
    throw new Error('围栏名称需为 1–60 个字符')
  }
  if (
    values.geofenceMinLatitude < -90 ||
    values.geofenceMaxLatitude > 90 ||
    values.geofenceMinLatitude >= values.geofenceMaxLatitude
  ) {
    throw new Error('围栏纬度范围需满足 -90 ≤ 最小纬度 < 最大纬度 ≤ 90')
  }
  if (
    values.geofenceMinLongitude < -180 ||
    values.geofenceMaxLongitude > 180 ||
    values.geofenceMinLongitude >= values.geofenceMaxLongitude
  ) {
    throw new Error('围栏经度范围需满足 -180 ≤ 最小经度 < 最大经度 ≤ 180')
  }
  return values
}

let demoBackend: DemoBackend | null = null

export function getDemoBackend(): DemoBackend {
  if (!demoBackend) {
    demoBackend = new DemoBackend()
  }
  return demoBackend
}
