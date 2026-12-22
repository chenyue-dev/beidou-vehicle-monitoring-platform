<script setup lang="ts">
import { nextTick, onMounted, onUnmounted, watch } from 'vue'
import '../mapWorker'
import * as maplibregl from 'maplibre-gl'
import type { GeoJSONSource, Map as MapLibreMap, Marker } from 'maplibre-gl'
import type { TrackPoint } from '../types'

const props = defineProps<{
  points: TrackPoint[]
  currentPoint: TrackPoint | null
}>()

let map: MapLibreMap | null = null
let currentMarker: Marker | null = null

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
          [121.866, 30.925],
          [121.89, 30.917],
          [121.915, 30.92],
          [121.94, 30.928],
        ],
      },
    },
  ],
}

function lineData() {
  return {
    type: 'Feature',
    properties: {},
    geometry: {
      type: 'LineString',
      coordinates: props.points.map((point) => [point.longitude, point.latitude]),
    },
  }
}

function anchorData() {
  return {
    type: 'FeatureCollection',
    features: props.points.length
      ? [props.points[0], props.points[props.points.length - 1]].map((point, index) => ({
          type: 'Feature',
          properties: { kind: index === 0 ? 'start' : 'end' },
          geometry: {
            type: 'Point',
            coordinates: [point.longitude, point.latitude],
          },
        }))
      : [],
  }
}

function syncTrack() {
  if (!map?.isStyleLoaded()) return
  const lineSource = map.getSource('playback-track') as GeoJSONSource | undefined
  const anchorSource = map.getSource('playback-anchors') as GeoJSONSource | undefined
  lineSource?.setData(lineData() as never)
  anchorSource?.setData(anchorData() as never)
}

function syncCurrentPoint() {
  if (!map || !props.currentPoint) return
  const lngLat: [number, number] = [props.currentPoint.longitude, props.currentPoint.latitude]
  if (!currentMarker) {
    const element = document.createElement('div')
    element.className = 'track-playback-marker'
    element.innerHTML = '<span class="direction-arrow">▲</span><span class="marker-core"></span>'
    currentMarker = new maplibregl.Marker({ element, anchor: 'center' })
      .setLngLat(lngLat)
      .addTo(map)
  } else {
    currentMarker.setLngLat(lngLat)
  }
  const arrow = currentMarker.getElement().querySelector<HTMLElement>('.direction-arrow')
  if (arrow) arrow.style.transform = `rotate(${props.currentPoint.directionDegrees}deg)`
}

function fitTrack() {
  if (!map || props.points.length === 0) return
  if (props.points.length === 1) {
    map.easeTo({
      center: [props.points[0].longitude, props.points[0].latitude],
      zoom: 15,
      duration: 500,
    })
    return
  }
  const bounds = new maplibregl.LngLatBounds()
  props.points.forEach((point) => bounds.extend([point.longitude, point.latitude]))
  map.fitBounds(bounds, { padding: 72, maxZoom: 15.5, duration: 650 })
}

onMounted(async () => {
  await nextTick()
  const container = document.getElementById('track-playback-map')
  if (!container) return
  const localMap = new maplibregl.Map({
    container,
    center: [121.902, 30.909],
    zoom: 12.6,
    pitch: 20,
    bearing: -5,
    attributionControl: false,
    style: {
      version: 8,
      sources: {
        'road-network': { type: 'geojson', data: roadNetwork as never },
      },
      layers: [
        { id: 'background', type: 'background', paint: { 'background-color': '#07131f' } },
        {
          id: 'road-glow',
          type: 'line',
          source: 'road-network',
          paint: { 'line-color': '#2fd4c2', 'line-width': 7, 'line-opacity': 0.04 },
        },
        {
          id: 'roads',
          type: 'line',
          source: 'road-network',
          paint: { 'line-color': '#355263', 'line-width': 1.3, 'line-opacity': 0.62 },
        },
      ],
    },
  })
  map = localMap
  localMap.addControl(new maplibregl.NavigationControl({ showCompass: true }), 'bottom-right')
  const setupTrackLayers = () => {
    if (localMap.getSource('playback-track')) {
      syncTrack()
      syncCurrentPoint()
      fitTrack()
      return
    }
    localMap.addSource('playback-track', {
      type: 'geojson',
      data: lineData() as never,
    })
    localMap.addSource('playback-anchors', {
      type: 'geojson',
      data: anchorData() as never,
    })
    localMap.addLayer({
      id: 'playback-track-glow',
      type: 'line',
      source: 'playback-track',
      paint: {
        'line-color': '#39d7c1',
        'line-width': 11,
        'line-opacity': 0.14,
        'line-blur': 8,
      },
    })
    localMap.addLayer({
      id: 'playback-track-line',
      type: 'line',
      source: 'playback-track',
      paint: {
        'line-color': '#72f4df',
        'line-width': 3,
        'line-opacity': 0.95,
      },
    })
    localMap.addLayer({
      id: 'playback-anchor-points',
      type: 'circle',
      source: 'playback-anchors',
      paint: {
        'circle-radius': 6,
        'circle-color': [
          'match',
          ['get', 'kind'],
          'start',
          '#65df9d',
          '#f3b45c',
        ],
        'circle-stroke-width': 2,
        'circle-stroke-color': '#07131f',
      },
    })
    syncTrack()
    syncCurrentPoint()
    fitTrack()
  }
  if (localMap.isStyleLoaded()) setupTrackLayers()
  else localMap.once('load', setupTrackLayers)
})

watch(() => props.points, () => {
  syncTrack()
  fitTrack()
}, { deep: true })

watch(() => props.currentPoint, syncCurrentPoint, { deep: true })

onUnmounted(() => {
  currentMarker?.remove()
  currentMarker = null
  map?.remove()
  map = null
})
</script>

<template>
  <div class="track-map-shell">
    <div id="track-playback-map" class="track-playback-map"></div>
    <div class="map-scanline"></div>
    <div class="map-caption">
      <span class="live-dot"></span>
      <span>HISTORICAL TRACK · WGS84</span>
    </div>
    <div class="map-legend">
      <span><i class="legend-dot playback-start"></i>起点</span>
      <span><i class="legend-dot warning"></i>终点</span>
      <span>◉ 当前回放</span>
    </div>
  </div>
</template>
