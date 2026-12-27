import { describe, expect, it } from 'vitest'
import {
  distanceToRouteMeters,
  getDemoRoute,
  getVehicleAssignment,
  routeLengthMeters,
  vehicleRoutePosition,
} from './routes'
import { createSeedVehicles } from './seed'

describe('demo road routes', () => {
  it('assigns every seeded vehicle to a real-road loop', () => {
    const vehicles = createSeedVehicles(new Date('2026-12-27T10:00:00Z'))

    for (const vehicle of vehicles) {
      const assignment = getVehicleAssignment(vehicle.id)
      expect(assignment, vehicle.id).not.toBeNull()
      const route = getDemoRoute(assignment!.routeId)
      expect(route, vehicle.id).not.toBeNull()
      expect(routeLengthMeters(route!)).toBeGreaterThan(1_000)
    }
  })

  it('starts the engineering vehicle inside the demo geofence', () => {
    const position = vehicleRoutePosition('veh-004', 0, 0)

    expect(position).not.toBeNull()
    expect(position!.latitude).toBeGreaterThanOrEqual(30.895)
    expect(position!.latitude).toBeLessThanOrEqual(30.900)
    expect(position!.longitude).toBeGreaterThanOrEqual(121.880)
    expect(position!.longitude).toBeLessThanOrEqual(121.888)
  })

  it('interpolates positions along route geometry', () => {
    const assignment = getVehicleAssignment('veh-001')!
    const route = getDemoRoute(assignment.routeId)!
    const position = vehicleRoutePosition('veh-001', 120_000, 0)!

    expect(distanceToRouteMeters(route, position.latitude, position.longitude)).toBeLessThan(1)
    expect(position.directionDegrees).toBeGreaterThanOrEqual(0)
    expect(position.directionDegrees).toBeLessThan(360)
  })
})
