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
