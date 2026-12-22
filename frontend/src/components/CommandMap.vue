<script setup lang="ts">
import { nextTick, onMounted, onUnmounted, watch, type PropType } from 'vue'
import '../mapWorker'
import * as maplibregl from 'maplibre-gl'
import type { Map as MapLibreMap, Marker } from 'maplibre-gl'
import type { Vehicle } from '../types'

const props = defineProps<{
  vehicles: Vehicle[]
}>()

const emit = defineEmits<{
  select: [vehicle: Vehicle]
}>()

let map: MapLibreMap | null = null
let container: HTMLElement | null = null
const markers = new Map<string, Marker>()

const roadNetwork = {
  type: 'FeatureCollection',
  features: [
    {
      type: 'Feature',
      properties: {},
      geometry: {
        type: 'LineString',
        coordinates: [
          [121.865, 30.902],
          [121.885, 30.906],
          [121.91, 30.904],
          [121.938, 30.912],
        ],
      },
    },
    {
      type: 'Feature',
      properties: {},
      geometry: {
        type: 'LineString',
        coordinates: [
          [121.878, 30.936],
          [121.892, 30.922],
          [121.9, 30.903],
          [121.908, 30.878],
        ],
      },
    },
    {
      type: 'Feature',
      properties: {},
      geometry: {
        type: 'LineString',
        coordinates: [
          [121.888, 30.878],
          [121.913, 30.89],
          [121.928, 30.907],
          [121.934, 30.934],
        ],
      },
    },
    {
      type: 'Feature',
      properties: {},
      geometry: {
        type: 'LineString',
        coordinates: [
          [121.866, 30.925],
          [121.89, 30.917],
          [121.915, 30.92],
          [121.94, 30.928],
        ],
      },
    },
  ],
}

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
      existing.getElement().className =
        `vehicle-marker status-${vehicle.status.toLowerCase()} risk-${vehicle.riskLevel.toLowerCase()}`
    } else {
      markers.set(vehicle.id, makeMarker(vehicle))
    }
  }
}

onMounted(async () => {
  await nextTick()
  container = document.getElementById('command-map')
  if (!container) return
  const localMap = new maplibregl.Map({
    container,
    center: [121.902, 30.909],
    zoom: 12.4,
    pitch: 28,
    bearing: -8,
    attributionControl: false,
    style: {
      version: 8,
      sources: {
        'road-network': { type: 'geojson', data: roadNetwork as never },
        'operating-zone': { type: 'geojson', data: operatingZone as never },
      },
      layers: [
        { id: 'background', type: 'background', paint: { 'background-color': '#07131f' } },
        {
          id: 'zone-fill',
          type: 'fill',
          source: 'operating-zone',
          paint: { 'fill-color': '#1fbfa3', 'fill-opacity': 0.045 },
        },
        {
          id: 'zone-line',
          type: 'line',
          source: 'operating-zone',
          paint: { 'line-color': '#39d7c1', 'line-width': 1.2, 'line-opacity': 0.48, 'line-dasharray': [3, 3] },
        },
        {
          id: 'road-glow',
          type: 'line',
          source: 'road-network',
          paint: { 'line-color': '#2fd4c2', 'line-width': 7, 'line-opacity': 0.05 },
        },
        {
          id: 'roads',
          type: 'line',
          source: 'road-network',
          paint: { 'line-color': '#355263', 'line-width': 1.5, 'line-opacity': 0.75 },
        },
      ],
    },
  })
  map = localMap
  localMap.addControl(new maplibregl.NavigationControl({ showCompass: true }), 'bottom-right')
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
