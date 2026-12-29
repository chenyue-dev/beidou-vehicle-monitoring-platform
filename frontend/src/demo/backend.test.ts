import { describe, expect, it } from 'vitest'
import { DemoBackend } from './backend'
import { distanceToRouteMeters, getDemoRoute, getVehicleAssignment } from './routes'

describe('DemoBackend', () => {
  it('authenticates the demo tenant account', async () => {
    const backend = new DemoBackend()

    const session = await backend.login('demo-park', 'admin', 'demo123')

    expect(session.tenantId).toBe('demo-park')
    expect(session.displayName).toBe('平台管理员')
    expect(session.roles).toEqual(['FLEET_ADMIN', 'DISPATCHER'])
    await expect(backend.login('demo-park', 'admin', 'wrong')).rejects.toThrow('用户名或密码错误')
    await expect(backend.login('other-tenant', 'admin', 'demo123')).rejects.toThrow('用户名或密码错误')
  })

  it('computes a consistent dashboard summary from the seeded fleet', async () => {
    const backend = new DemoBackend()
    const summary = await backend.dashboard()

    expect(summary.totalVehicles).toBe(12)
    expect(summary.onlineVehicles).toBe(10)
    expect(summary.onlineRate).toBe(83.3)
    expect(summary.activeAlarms).toBe(4)
    expect(summary.criticalAlarms).toBe(1)
    expect(summary.regulatedTerminals).toBe(3)
    expect(summary.alarmTrend).toHaveLength(13)
    expect(summary.vehicleDistribution.reduce((total, item) => total + item.count, 0)).toBe(12)
  })

  it('exposes terminal ids on vehicle views', async () => {
    const backend = new DemoBackend()
    const vehicles = await backend.listVehicles()

    expect(vehicles).toHaveLength(12)
    expect(vehicles.every((vehicle) => vehicle.terminalId?.length === 12)).toBe(true)
    expect(vehicles.map((vehicle) => vehicle.terminalId)).toContain('013800000001')
  })

  it('resolves alarms and reduces the active alarm count', async () => {
    const backend = new DemoBackend()
    const before = await backend.dashboard()

    const resolved = await backend.resolveAlarm('alm-001')
    const after = await backend.dashboard()

    expect(resolved.status).toBe('RESOLVED')
    expect(resolved.assignee).toBe('admin')
    expect(resolved.handledAt).not.toBeNull()
    expect(after.activeAlarms).toBe(before.activeAlarms - 1)
    await expect(backend.resolveAlarm('missing-alarm')).rejects.toThrow('告警不存在')
  })

  it('keeps handling notes, assignee and audit records in the browser demo', async () => {
    const backend = new DemoBackend()

    const resolved = await backend.resolveAlarm('alm-001', '已电话联系司机，现场整改完成')
    const logs = await backend.auditLogs()

    expect(resolved.status).toBe('RESOLVED')
    expect(resolved.assignee).toBe('admin')
    expect(resolved.handlingNote).toBe('已电话联系司机，现场整改完成')
    expect(logs[0].action).toBe('ALARM_RESOLVE')
    expect(logs[0].actor).toBe('admin')
    expect(logs[0].detail).toContain('已电话联系司机，现场整改完成')
  })

  it('supports the safety officer role and restricts rule changes to administrators', async () => {
    const backend = new DemoBackend()
    const session = await backend.login('demo-park', 'safety', 'demo123')

    expect(session.displayName).toBe('安全员')
    expect(session.roles).toEqual(['SAFETY_OFFICER'])

    const acknowledged = await backend.acknowledgeAlarm('alm-002', '已电话核实，车辆正在驶离')
    expect(acknowledged.status).toBe('ACKNOWLEDGED')
    expect(acknowledged.assignee).toBe('safety')
    expect(acknowledged.handlingNote).toBe('已电话核实，车辆正在驶离')

    const settings = await backend.alarmSettings()
    await expect(
      backend.updateAlarmSettings({
        speedingThresholdKph: 20,
        offlineThresholdMinutes: settings.offlineThresholdMinutes,
        parkingSpeedThresholdKph: settings.parkingSpeedThresholdKph,
        parkingTimeoutMinutes: settings.parkingTimeoutMinutes,
        fatigueSpeedThresholdKph: settings.fatigueSpeedThresholdKph,
        fatigueDrivingLimitMinutes: settings.fatigueDrivingLimitMinutes,
        geofenceEnabled: settings.geofenceEnabled,
        geofenceName: settings.geofenceName,
        geofenceMinLatitude: settings.geofenceMinLatitude,
        geofenceMaxLatitude: settings.geofenceMaxLatitude,
        geofenceMinLongitude: settings.geofenceMinLongitude,
        geofenceMaxLongitude: settings.geofenceMaxLongitude,
      }),
    ).rejects.toThrow('仅平台管理员')
  })

  it('evaluates browser-side rules against saved thresholds without random alarms', async () => {
    const backend = new DemoBackend()
    const settings = await backend.alarmSettings()

    await backend.updateAlarmSettings({
      speedingThresholdKph: 10,
      offlineThresholdMinutes: settings.offlineThresholdMinutes,
      parkingSpeedThresholdKph: settings.parkingSpeedThresholdKph,
      parkingTimeoutMinutes: settings.parkingTimeoutMinutes,
      fatigueSpeedThresholdKph: settings.fatigueSpeedThresholdKph,
      fatigueDrivingLimitMinutes: settings.fatigueDrivingLimitMinutes,
      geofenceEnabled: settings.geofenceEnabled,
      geofenceName: settings.geofenceName,
      geofenceMinLatitude: settings.geofenceMinLatitude,
      geofenceMaxLatitude: settings.geofenceMaxLatitude,
      geofenceMinLongitude: settings.geofenceMinLongitude,
      geofenceMaxLongitude: settings.geofenceMaxLongitude,
    })
    await backend.tick()

    const alarms = await backend.listAlarms()
    const speeding = alarms.filter((alarm) => alarm.type === 'SPEEDING')
    expect(speeding.some((alarm) => alarm.summary.includes('阈值 10 km/h'))).toBe(true)
    expect(speeding.every((alarm) => alarm.source === 'PLATFORM_RULE')).toBe(true)
    expect(alarms[0].level).toBe('CRITICAL')
    const logs = await backend.auditLogs()
    expect(logs[0].action).toBe('ALARM_SETTINGS_UPDATE')
  })

  it('simulates terminal and offline drills with explicit in-memory markers', async () => {
    const backend = new DemoBackend()

    const sos = await backend.simulateDrill('terminal_sos', 'veh-001')
    expect(sos.type).toBe('EMERGENCY_SOS')
    expect(sos.source).toBe('TERMINAL_REPORT')
    expect(sos.level).toBe('CRITICAL')
    expect(sos.summary).toContain('演练模拟')
    expect((await backend.listAlarms())[0].id).toBe(sos.id)
    await expect(backend.simulateDrill('terminal_sos', 'veh-001')).rejects.toThrow('未闭环')

    const offline = await backend.simulateDrill('offline', 'veh-003')
    expect(offline.type).toBe('DEVICE_OFFLINE')
    expect(offline.source).toBe('PLATFORM_RULE')
    expect(offline.summary).toContain('离线超过 10 分钟（演练模拟）')
    const vehicles = await backend.listVehicles()
    expect(vehicles.find((vehicle) => vehicle.id === 'veh-003')?.status).toBe('OFFLINE')
    await expect(backend.simulateDrill('offline', 'veh-003')).rejects.toThrow('仅在线或待机')

    const logs = await backend.auditLogs()
    expect(logs.filter((log) => log.action === 'DEMO_ALARM_SIMULATED')).toHaveLength(2)
  })

  it('allows only administrators to run the alarm drill', async () => {
    const backend = new DemoBackend()
    await backend.login('demo-park', 'safety', 'demo123')

    await expect(backend.simulateDrill('terminal_sos', 'veh-001')).rejects.toThrow('仅平台管理员')
  })

  it('binds, replaces and unbinds terminals while rejecting duplicates', async () => {
    const backend = new DemoBackend()

    const bound = await backend.bindTerminal('veh-001', '013800000099')
    expect(bound.terminalId).toBe('013800000099')
    await expect(backend.bindTerminal('veh-002', '013800000099')).rejects.toThrow('已绑定')
    await expect(backend.bindTerminal('veh-001', 'bad')).rejects.toThrow('12 位十六进制')

    const unbound = await backend.bindTerminal('veh-001', ' ')
    expect(unbound.terminalId).toBeNull()
  })

  it('generates a bounded historical track within the requested range', async () => {
    const backend = new DemoBackend()
    const to = new Date()
    const from = new Date(to.getTime() - 2 * 60 * 60 * 1000)

    const track = await backend.track('veh-001', from.toISOString(), to.toISOString())

    expect(track.vehicle.id).toBe('veh-001')
    expect(track.pointCount).toBe(track.points.length)
    expect(track.pointCount).toBeGreaterThan(0)
    expect(track.pointCount).toBeLessThanOrEqual(121)
    expect(track.distanceKm).toBeGreaterThan(0)
    const timestamps = track.points.map((point) => new Date(point.reportedAt).getTime())
    expect(Math.max(...timestamps) - Math.min(...timestamps)).toBeLessThanOrEqual(10 * 60 * 1000)
    for (const point of track.points) {
      const reportedAt = new Date(point.reportedAt).getTime()
      expect(reportedAt).toBeGreaterThanOrEqual(from.getTime())
      expect(reportedAt).toBeLessThanOrEqual(to.getTime() + 1000)
      expect(point.directionDegrees).toBeGreaterThanOrEqual(0)
      expect(point.directionDegrees).toBeLessThan(360)
    }
  })

  it('keeps every historical track point on the configured real-road route', async () => {
    const backend = new DemoBackend()
    const to = new Date()
    const from = new Date(to.getTime() - 10 * 60 * 1000)

    const track = await backend.track('veh-003', from.toISOString(), to.toISOString())

    const route = getDemoRoute(getVehicleAssignment('veh-003')!.routeId)!
    expect(track.points.length).toBeGreaterThan(0)
    for (const point of track.points) {
      expect(distanceToRouteMeters(route, point.latitude, point.longitude)).toBeLessThan(3)
    }
  })

  it('moves online vehicles along their route instead of randomly jittering', async () => {
    const backend = new DemoBackend()
    await backend.tick()
    const vehicles = await backend.listVehicles()

    for (const vehicle of vehicles.filter((item) => item.status === 'ONLINE')) {
      const assignment = getVehicleAssignment(vehicle.id)
      const route = assignment ? getDemoRoute(assignment.routeId) : null
      expect(route).not.toBeNull()
      expect(distanceToRouteMeters(route!, vehicle.latitude, vehicle.longitude)).toBeLessThan(3)
    }
  })

  it('rejects invalid track ranges', async () => {
    const backend = new DemoBackend()
    const now = Date.now()

    await expect(
      backend.track('veh-001', new Date(now).toISOString(), new Date(now - 1000).toISOString()),
    ).rejects.toThrow('开始时间必须早于结束时间')
    await expect(
      backend.track('veh-001', new Date(now - 25 * 3600_000).toISOString(), new Date(now).toISOString()),
    ).rejects.toThrow('24 小时')
    await expect(
      backend.track('missing-vehicle', new Date(now - 1000).toISOString(), new Date(now).toISOString()),
    ).rejects.toThrow('车辆不存在')
  })

  it('decodes the protocol lab sample frame', async () => {
    const backend = new DemoBackend()
    const sample = await backend.sampleFrame()
    const decoded = await backend.decodeFrame(sample.hex)

    expect(decoded.messageId).toBe(0x0200)
    expect(decoded.location?.latitude).toBeCloseTo(30.9132, 6)
    expect(decoded.location?.alarmBits).toContain('超速报警')
  })
})
