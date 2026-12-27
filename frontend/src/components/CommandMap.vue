<script setup lang="ts">
import { nextTick, onMounted, onUnmounted, ref, watch, type PropType } from 'vue'
import '../mapWorker'
import * as maplibregl from 'maplibre-gl'
import type { Map as MapLibreMap, Marker } from 'maplibre-gl'
import type { Vehicle } from '../types'
import { createRasterStyle, getBasemap } from '../mapBasemap'
import { demoRouteBounds } from '../demo/routes'

const props = defineProps<{
  vehicles: Vehicle[]
}>()

const emit = defineEmits<{
  select: [vehicle: Vehicle]
}>()

let map: MapLibreMap | null = null
let container: HTMLElement | null = null
const basemapLoading = ref(true)
const markers = new Map<string, Marker>()

const operatingZone = {
  type: 'Feature',
  properties: {},
  geometry: {
    type: 'Polygon',
    coordinates: [
      [
        [121.878, 30.932],
        [121.927, 30.936],
        [121.939, 30.894],
        [121.901, 30.881],
        [121.873, 30.899],
        [121.878, 30.932],
      ],
    ],
  },
}

function makeMarker(vehicle: Vehicle) {
  const element = document.createElement('button')
  element.className = `vehicle-marker status-${vehicle.status.toLowerCase()} risk-${vehicle.riskLevel.toLowerCase()}`
  element.innerHTML = `<span class="vehicle-pulse"></span><span class="vehicle-glyph">${vehicle.vehicleType === 'FORKLIFT' ? '▦' : '▲'}</span>`
  element.title = `${vehicle.plateNo} · ${vehicle.vehicleName}`
  element.addEventListener('click', () => emit('select', vehicle))
  return new maplibregl.Marker({ element, anchor: 'center' })
    .setLngLat([vehicle.longitude, vehicle.latitude])
    .addTo(map!)
}

function applyMarkerState(element: HTMLElement, vehicle: Vehicle) {
  element.classList.remove(
    'status-online',
    'status-idle',
    'status-offline',
    'status-maintenance',
    'risk-normal',
    'risk-watch',
    'risk-high',
  )
  element.classList.add(
    `status-${vehicle.status.toLowerCase()}`,
    `risk-${vehicle.riskLevel.toLowerCase()}`,
  )
  element.title = `${vehicle.plateNo} · ${vehicle.vehicleName}`
}

function syncMarkers() {
  if (!map) return
  const visibleIds = new Set(props.vehicles.map((vehicle) => vehicle.id))
  for (const [id, marker] of markers) {
    if (!visibleIds.has(id)) {
      marker.remove()
      markers.delete(id)
    }
  }
  for (const vehicle of props.vehicles) {
    const existing = markers.get(vehicle.id)
    if (existing) {
      existing.setLngLat([vehicle.longitude, vehicle.latitude])
      applyMarkerState(existing.getElement(), vehicle)
    } else {
      markers.set(vehicle.id, makeMarker(vehicle))
    }
  }
}

function addOperatingZone(localMap: MapLibreMap) {
  if (localMap.getSource('operating-zone')) return
  localMap.addSource('operating-zone', { type: 'geojson', data: operatingZone as never })
  localMap.addLayer({
    id: 'zone-fill',
    type: 'fill',
    source: 'operating-zone',
    paint: { 'fill-color': '#1fbfa3', 'fill-opacity': 0.045 },
  })
  localMap.addLayer({
    id: 'zone-line',
    type: 'line',
    source: 'operating-zone',
    paint: { 'line-color': '#39d7c1', 'line-width': 1.2, 'line-opacity': 0.48, 'line-dasharray': [3, 3] },
  })
}

onMounted(async () => {
  await nextTick()
  container = document.getElementById('command-map')
  if (!container) return
  const basemap = getBasemap()
  const localMap = new maplibregl.Map({
    container,
    center: [121.902, 30.909],
    zoom: 12.4,
    pitch: 28,
    bearing: -8,
    attributionControl: false,
    style: basemap.styleUrl ?? createRasterStyle(basemap),
  })
  map = localMap
  localMap.addControl(new maplibregl.NavigationControl({ showCompass: true }), 'bottom-right')
  localMap.addControl(
    new maplibregl.AttributionControl({
      compact: false,
      ...(basemap.customAttribution ? { customAttribution: basemap.customAttribution } : {}),
    }),
    'bottom-right',
  )
  const markBasemapReady = () => {
    basemapLoading.value = false
    addOperatingZone(localMap)
    const bounds = demoRouteBounds()
    localMap.fitBounds(
      [
        [bounds.minLongitude, bounds.minLatitude],
        [bounds.maxLongitude, bounds.maxLatitude],
      ],
      { padding: 36, maxZoom: 12.8, duration: 0 },
    )
  }
  if (localMap.isStyleLoaded()) markBasemapReady()
  else localMap.once('load', markBasemapReady)
  syncMarkers()
})

watch(() => props.vehicles, syncMarkers, { deep: true })

onUnmounted(() => {
  markers.forEach((marker) => marker.remove())
  markers.clear()
  map?.remove()
  map = null
})
</script>

<template>
  <div class="map-shell">
    <div id="command-map" class="command-map"></div>
    <div class="map-scanline"></div>
    <div v-if="basemapLoading" class="map-loading">
      <span class="live-dot"></span>正在加载真实底图…
    </div>
    <div class="map-caption">
      <span class="live-dot"></span>
      <span>LIVE VEHICLE POSITIONS</span>
    </div>
    <div class="map-legend">
      <span><i class="legend-dot online"></i>在线</span>
      <span><i class="legend-dot warning"></i>风险</span>
      <span><i class="legend-dot offline"></i>离线</span>
    </div>
  </div>
</template>
