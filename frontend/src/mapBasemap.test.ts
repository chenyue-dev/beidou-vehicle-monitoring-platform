import { afterEach, describe, expect, it, vi } from 'vitest'
import { createRasterStyle, getBasemap } from './mapBasemap'

describe('map basemap discovery', () => {
  afterEach(() => {
    vi.unstubAllEnvs()
  })

  it('uses the keyless OpenFreeMap dark style by default', () => {
    vi.stubEnv('VITE_MAP_STYLE_URL', '')
    vi.stubEnv('VITE_MAP_TILE_URL', '')
    vi.stubEnv('VITE_MAP_BASEMAP', '')

    const basemap = getBasemap()

    expect(basemap.styleUrl).toBe('https://tiles.openfreemap.org/styles/dark')
    expect(basemap.attribution).toContain('OpenStreetMap')
  })

  it('supports custom raster tiles and attribution', () => {
    vi.stubEnv('VITE_MAP_STYLE_URL', '')
    vi.stubEnv('VITE_MAP_TILE_URL', 'https://tiles.example.com/{z}/{x}/{y}.png')
    vi.stubEnv('VITE_MAP_ATTRIBUTION', 'Example Maps')

    const basemap = getBasemap()
    const style = createRasterStyle(basemap)

    expect(basemap.rasterTiles).toEqual(['https://tiles.example.com/{z}/{x}/{y}.png'])
    expect(style.sources.basemap).toMatchObject({
      type: 'raster',
      tiles: ['https://tiles.example.com/{z}/{x}/{y}.png'],
      attribution: 'Example Maps',
    })
    expect(style.layers.map((layer) => layer.id)).toEqual(['background', 'basemap'])
  })

  it('supports a custom MapLibre style URL', () => {
    vi.stubEnv('VITE_MAP_STYLE_URL', 'https://maps.example.com/style.json')
    vi.stubEnv('VITE_MAP_TILE_URL', '')
    vi.stubEnv('VITE_MAP_ATTRIBUTION', 'Example Maps')

    const basemap = getBasemap()

    expect(basemap.styleUrl).toBe('https://maps.example.com/style.json')
    expect(basemap.customAttribution).toBe('Example Maps')
  })
})
