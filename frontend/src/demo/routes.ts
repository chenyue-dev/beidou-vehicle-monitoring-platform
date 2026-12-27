import routeData from './routes.json'

export interface DemoRoute {
  id: string
  name: string
  loop: boolean
  coordinates: [number, number][]
}

export interface RouteAssignment {
  routeId: string
  startFraction: number
  speedKph: number
}

export interface DemoRouteData {
  version: number
  source: string
  routes: DemoRoute[]
  vehicles: Record<string, RouteAssignment>
}

export interface RoutePosition {
  latitude: number
  longitude: number
  directionDegrees: number
}

interface RouteSegment {
  start: [number, number]
  end: [number, number]
  lengthMeters: number
  cumulativeEnd: number
  directionDegrees: number
}

interface RouteGeometry {
  segments: RouteSegment[]
  lengthMeters: number
}

const EARTH_RADIUS_METERS = 6_371_000
const data = routeData as unknown as DemoRouteData
const routeById = new Map(data.routes.map((route) => [route.id, route]))
const assignmentByVehicle = new Map(Object.entries(data.vehicles))
const geometryCache = new Map<string, RouteGeometry>()

function radians(value: number) {
  return (value * Math.PI) / 180
}

function distanceMeters(lat1: number, lng1: number, lat2: number, lng2: number) {
  const deltaLat = radians(lat2 - lat1)
  const deltaLng = radians(lng2 - lng1)
  const value =
    Math.sin(deltaLat / 2) ** 2 +
    Math.cos(radians(lat1)) * Math.cos(radians(lat2)) * Math.sin(deltaLng / 2) ** 2
  return EARTH_RADIUS_METERS * 2 * Math.atan2(Math.sqrt(value), Math.sqrt(1 - value))
}

function directionDegrees(lng1: number, lat1: number, lng2: number, lat2: number) {
  const startLat = radians(lat1)
  const endLat = radians(lat2)
  const deltaLng = radians(lng2 - lng1)
  const y = Math.sin(deltaLng) * Math.cos(endLat)
  const x = Math.cos(startLat) * Math.sin(endLat) - Math.sin(startLat) * Math.cos(endLat) * Math.cos(deltaLng)
  return ((Math.atan2(y, x) * 180) / Math.PI + 360) % 360
}

function geometryFor(route: DemoRoute): RouteGeometry {
  const cached = geometryCache.get(route.id)
  if (cached) return cached

  const coordinates = route.coordinates
  const segments: RouteSegment[] = []
  let cumulative = 0
  const segmentCount = route.loop ? coordinates.length : coordinates.length - 1
  for (let index = 0; index < segmentCount; index += 1) {
    const start = coordinates[index]
    const end = coordinates[(index + 1) % coordinates.length]
    const lengthMeters = distanceMeters(start[1], start[0], end[1], end[0])
    cumulative += lengthMeters
    segments.push({
      start,
      end,
      lengthMeters,
      cumulativeEnd: cumulative,
      directionDegrees: directionDegrees(start[0], start[1], end[0], end[1]),
    })
  }
  const geometry = { segments, lengthMeters: cumulative }
  geometryCache.set(route.id, geometry)
  return geometry
}

export function getDemoRoute(routeId: string): DemoRoute | null {
  return routeById.get(routeId) ?? null
}

export function getVehicleAssignment(vehicleId: string): RouteAssignment | null {
  return assignmentByVehicle.get(vehicleId) ?? null
}

export function routeLengthMeters(route: DemoRoute): number {
  return geometryFor(route).lengthMeters
}

export function routePositionAt(route: DemoRoute, distance: number): RoutePosition | null {
  const geometry = geometryFor(route)
  if (!geometry.segments.length) return null
  const normalized = route.loop
    ? ((distance % geometry.lengthMeters) + geometry.lengthMeters) % geometry.lengthMeters
    : Math.min(Math.max(distance, 0), geometry.lengthMeters)

  let low = 0
  let high = geometry.segments.length - 1
  while (low < high) {
    const middle = Math.floor((low + high) / 2)
    if (geometry.segments[middle].cumulativeEnd >= normalized) high = middle
    else low = middle + 1
  }
  const segment = geometry.segments[low]
  const segmentStart = segment.cumulativeEnd - segment.lengthMeters
  const ratio = segment.lengthMeters === 0 ? 0 : (normalized - segmentStart) / segment.lengthMeters
  return {
    latitude: segment.start[1] + (segment.end[1] - segment.start[1]) * ratio,
    longitude: segment.start[0] + (segment.end[0] - segment.start[0]) * ratio,
    directionDegrees: segment.directionDegrees,
  }
}

export function vehicleRoutePosition(
  vehicleId: string,
  timeMs: number,
  referenceMs: number,
): RoutePosition | null {
  const assignment = getVehicleAssignment(vehicleId)
  if (!assignment) return null
  const route = getDemoRoute(assignment.routeId)
  if (!route) return null
  const length = routeLengthMeters(route)
  const travelled =
    assignment.startFraction * length + ((timeMs - referenceMs) / 1000) * (assignment.speedKph / 3.6)
  return routePositionAt(route, travelled)
}

export function distanceToRouteMeters(route: DemoRoute, latitude: number, longitude: number): number {
  const geometry = geometryFor(route)
  const cosLat = Math.cos(radians(latitude))
  let best = Infinity
  for (const segment of geometry.segments) {
    const ax = (segment.start[0] - longitude) * 111_320 * cosLat
    const ay = (segment.start[1] - latitude) * 110_540
    const bx = (segment.end[0] - longitude) * 111_320 * cosLat
    const by = (segment.end[1] - latitude) * 110_540
    const dx = bx - ax
    const dy = by - ay
    const ratio = dx === 0 && dy === 0 ? 0 : Math.min(1, Math.max(0, -(ax * dx + ay * dy) / (dx * dx + dy * dy)))
    const x = ax + dx * ratio
    const y = ay + dy * ratio
    best = Math.min(best, Math.hypot(x, y))
  }
  return best
}

export function demoRouteBounds() {
  let minLatitude = Infinity
  let maxLatitude = -Infinity
  let minLongitude = Infinity
  let maxLongitude = -Infinity
  for (const route of data.routes) {
    for (const [longitude, latitude] of route.coordinates) {
      minLatitude = Math.min(minLatitude, latitude)
      maxLatitude = Math.max(maxLatitude, latitude)
      minLongitude = Math.min(minLongitude, longitude)
      maxLongitude = Math.max(maxLongitude, longitude)
    }
  }
  return { minLatitude, maxLatitude, minLongitude, maxLongitude }
}
