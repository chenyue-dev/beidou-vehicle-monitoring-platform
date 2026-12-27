import type { StyleSpecification } from 'maplibre-gl'

export interface BasemapConfig {
  styleUrl?: string
  rasterTiles?: string[]
  attribution: string
  customAttribution?: string
  maxzoom: number
}

const openFreeMapAttribution =
  '&copy; <a href="https://openfreemap.org" target="_blank" rel="noopener">OpenFreeMap</a> ' +
  '&copy; <a href="https://www.openmaptiles.org/" target="_blank" rel="noopener">OpenMapTiles</a> ' +
  '· Data from <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a>'

const osmAttribution =
  '&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a> contributors'

function openFreeMap(url: string): BasemapConfig {
  return {
    styleUrl: `https://tiles.openfreemap.org/styles/${url}`,
    attribution: openFreeMapAttribution,
    maxzoom: 19,
  }
}

export function getBasemap(): BasemapConfig {
  const customStyle = import.meta.env.VITE_MAP_STYLE_URL?.trim()
  if (customStyle) {
    return {
      styleUrl: customStyle,
      attribution: import.meta.env.VITE_MAP_ATTRIBUTION?.trim() || openFreeMapAttribution,
      customAttribution: import.meta.env.VITE_MAP_ATTRIBUTION?.trim() || undefined,
      maxzoom: 19,
    }
  }

  const customTiles = import.meta.env.VITE_MAP_TILE_URL?.trim()
  if (customTiles) {
    return {
      rasterTiles: [customTiles],
      attribution: import.meta.env.VITE_MAP_ATTRIBUTION?.trim() || osmAttribution,
      maxzoom: 19,
    }
  }

  switch (import.meta.env.VITE_MAP_BASEMAP) {
    case 'openfreemap-positron':
      return openFreeMap('positron')
    case 'openfreemap-bright':
      return openFreeMap('bright')
    case 'openfreemap-liberty':
      return openFreeMap('liberty')
    case 'osm':
      return {
        rasterTiles: ['https://tile.openstreetmap.org/{z}/{x}/{y}.png'],
        attribution: osmAttribution,
        maxzoom: 19,
      }
    case 'osm-de':
      return {
        rasterTiles: ['https://tile.openstreetmap.de/{z}/{x}/{y}.png'],
        attribution: osmAttribution,
        maxzoom: 19,
      }
    default:
      return openFreeMap('dark')
  }
}

export function createRasterStyle(basemap: BasemapConfig): StyleSpecification {
  return {
    version: 8,
    sources: {
      basemap: {
        type: 'raster',
        tiles: basemap.rasterTiles ?? [],
        tileSize: 256,
        maxzoom: basemap.maxzoom,
        attribution: basemap.attribution,
      },
    },
    layers: [
      { id: 'background', type: 'background', paint: { 'background-color': '#07131f' } },
      {
        id: 'basemap',
        type: 'raster',
        source: 'basemap',
        paint: { 'raster-opacity': 1, 'raster-fade-duration': 180 },
      },
    ],
  }
}
