import { useEffect, useRef, useState } from 'react'
import {
  icon, latLng, map as createMap, marker, tileLayer,
} from 'leaflet'
import type { LatLng, LeafletMouseEvent, Map as LeafletMap, Marker } from 'leaflet'
import 'leaflet/dist/leaflet.css'
import markerUrl from 'leaflet/dist/images/marker-icon.png'
import markerRetinaUrl from 'leaflet/dist/images/marker-icon-2x.png'
import markerShadowUrl from 'leaflet/dist/images/marker-shadow.png'
import type { EventLocation } from './api'

const tilesKey = import.meta.env.VITE_YANDEX_TILES_API_KEY?.trim()
export const eventMapAvailable = Boolean(tilesKey)

const tileUrl = 'https://tiles.api-maps.yandex.ru/v1/tiles/'
  + '?x={x}&y={y}&z={z}&lang=ru_RU&l=map&projection=web_mercator&apikey='
  + encodeURIComponent(tilesKey ?? '')

const locationIcon = icon({
  iconUrl: markerUrl,
  iconRetinaUrl: markerRetinaUrl,
  shadowUrl: markerShadowUrl,
  iconSize: [25, 41],
  iconAnchor: [12, 41],
  shadowSize: [41, 41],
  shadowAnchor: [12, 41],
})

function toLocation(point: LatLng): EventLocation {
  const { lat, lng } = point.wrap()
  return { latitude: Number(lat.toFixed(6)), longitude: Number(lng.toFixed(6)) }
}

export function eventMapLink(point: EventLocation | null) {
  const url = new URL('https://yandex.ru/maps/')
  if (point) {
    const coordinates = `${point.longitude},${point.latitude}`
    url.searchParams.set('ll', coordinates)
    url.searchParams.set('pt', coordinates)
    url.searchParams.set('z', '16')
  }
  return url.href
}

export function EventMap({ point, onPick, disabled = false }: {
  point: EventLocation | null
  onPick?: (point: EventLocation) => void
  disabled?: boolean
}) {
  const containerRef = useRef<HTMLDivElement>(null)
  const mapRef = useRef<LeafletMap | null>(null)
  const markerRef = useRef<Marker | null>(null)
  const [initialPoint] = useState(point)
  const [status, setStatus] = useState<'loading' | 'ready' | 'error'>('loading')
  const canPick = Boolean(onPick && !disabled && status === 'ready')

  useEffect(() => {
    const container = containerRef.current
    if (!container) return

    const map = createMap(container, { scrollWheelZoom: false, worldCopyJump: true })
      .setView(initialPoint ? latLng(initialPoint.latitude, initialPoint.longitude) : latLng(55.75, 37.62),
        initialPoint ? 16 : 4)
    mapRef.current = map
    const tiles = tileLayer(tileUrl, { maxZoom: 20, referrerPolicy: 'strict-origin-when-cross-origin' })
    let loadedTile = false
    tiles.on('loading', () => { loadedTile = false })
    tiles.on('tileload', () => { loadedTile = true })
    tiles.on('load', () => setStatus(loadedTile ? 'ready' : 'error'))
    tiles.addTo(map)

    const resize = new ResizeObserver(() => map.invalidateSize({ pan: false }))
    resize.observe(container)
    return () => {
      resize.disconnect()
      tiles.off()
      map.remove()
      mapRef.current = null
      markerRef.current = null
    }
  }, [initialPoint])

  useEffect(() => {
    const map = mapRef.current
    if (!map) return

    if (!point) {
      markerRef.current?.remove()
      markerRef.current = null
    } else {
      const position = latLng(point.latitude, point.longitude)
      if (markerRef.current) markerRef.current.setLatLng(position)
      else markerRef.current = marker(position, {
        icon: locationIcon, interactive: false, keyboard: false, alt: 'Место проведения',
      }).addTo(map)
    }
  }, [point])

  useEffect(() => {
    const map = mapRef.current
    if (!map || !onPick || !canPick) return

    const pick = (event: LeafletMouseEvent) => onPick(toLocation(event.latlng))
    map.on('click', pick)
    return () => { map.off('click', pick) }
  }, [canPick, onPick])

  return (
    <div className="event-map">
      {onPick && <p className="muted">Нажмите на карту, чтобы поставить метку.</p>}
      <div className="event-map-frame">
        <div ref={containerRef} className="event-map-canvas" data-pickable={canPick}
          role="region" aria-label="Карта места проведения" />
        <a className="event-map-logo" href="https://yandex.ru/maps/" target="_blank" rel="noreferrer">
          <img src="/yandex-maps-logo.png" width="88" height="48" alt="Яндекс Карты" />
        </a>
      </div>
      {status === 'loading' && <p className="muted" role="status">Загружаем карту…</p>}
      {status === 'error' && <p className="muted" role="status">Не удалось загрузить карту Яндекса.</p>}
      <div className="event-map-actions">
        {onPick && status === 'ready' && (
          <button type="button" className="text-button" disabled={disabled} onClick={() => {
            if (mapRef.current) onPick(toLocation(mapRef.current.getCenter()))
          }}>Поставить метку в центре карты</button>
        )}
        <a className="back-link" href={eventMapLink(point)} target="_blank" rel="noreferrer">
          Открыть в Яндекс Картах
        </a>
      </div>
    </div>
  )
}
