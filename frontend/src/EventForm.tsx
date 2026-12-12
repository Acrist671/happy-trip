import { useState } from 'react'
import type { ReactNode, SubmitEvent } from 'react'
import { errorMessage, isUnauthorized } from './api'
import type { EventFields, EventLocation } from './api'
import { CurrencySelect } from './CurrencySelect'
import { EventMap, eventMapAvailable } from './EventMap'
import { Notice } from './feedback'
import { createScheduleClock } from './scheduleTime'
import { defaultTimeZone, TimeZoneSelect } from './TimeZoneSelect'
import type { OnUnauthorized } from './useResource'

const utcTime = new Intl.DateTimeFormat('ru-RU', { timeZone: 'UTC', hour: '2-digit', minute: '2-digit' })

function scheduleClock(timeZone: string) {
  if (!timeZone) return null

  try {
    return createScheduleClock(timeZone)
  } catch {
    return null
  }
}

type EventFormProps = {
  initial?: EventFields
  onSave: (fields: EventFields) => Promise<void>
  onUnauthorized: OnUnauthorized
  cancel: ReactNode
}

export function EventForm({ initial, onSave, onUnauthorized, cancel }: EventFormProps) {
  const original = initial ? scheduleClock(initial.timeZone)?.toInput(initial.startsAt) : undefined
  const [timeZone, setTimeZone] = useState(initial?.timeZone ?? defaultTimeZone)
  const [startTime, setStartTime] = useState(original?.value ?? '')
  const [occurrence, setOccurrence] = useState(original?.occurrence ?? 0)
  const [point, setPoint] = useState<EventLocation | null>(() =>
    typeof initial?.latitude === 'number' && typeof initial.longitude === 'number'
      ? { latitude: initial.latitude, longitude: initial.longitude } : null,
  )
  const [showMap, setShowMap] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const clock = scheduleClock(timeZone)
  const instants = clock?.toInstants(startTime) ?? []
  const sameStart = initial && timeZone === initial.timeZone
    && startTime === original?.value && occurrence === original.occurrence

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy) return
    const form = new FormData(event.currentTarget)
    const field = (name: keyof EventFields) => String(form.get(name) ?? '').trim()
    const startsAt = sameStart ? initial.startsAt : instants[occurrence]
    if (!clock || !startsAt || Date.parse(startsAt) <= Date.now()) {
      setError(!clock ? 'Укажите действительный часовой пояс.'
        : !startsAt ? 'Это местное время не существует в выбранном часовом поясе.'
          : 'Время начала должно быть в будущем.')
      return
    }
    const cost = field('estimatedCost')
    const currency = field('currency')
    if (Boolean(cost) !== Boolean(currency)) {
      setError('Укажите сумму и валюту вместе.')
      return
    }

    setBusy(true)
    setError('')
    try {
      await onSave({
        title: field('title'),
        venue: field('venue'),
        latitude: point?.latitude ?? null,
        longitude: point?.longitude ?? null,
        startsAt,
        timeZone,
        description: field('description') || null,
        url: field('url') || null,
        estimatedCost: cost ? Number(cost) : null,
        currency: currency || null,
      })
    } catch (failure) {
      if (isUnauthorized(failure)) onUnauthorized()
      else setError(errorMessage(failure))
    } finally {
      setBusy(false)
    }
  }

  return (
    <form className="event-form" onSubmit={submit}>
      {error && <Notice>{error}</Notice>}
      <fieldset className="form-fields" disabled={busy}>
        <label>
          Название
          <input name="title" defaultValue={initial?.title} placeholder="Например, боулинг в субботу"
            maxLength={100} required />
        </label>
        <label>
          Место
          <input name="venue" defaultValue={initial?.venue} placeholder="Название площадки и адрес"
            maxLength={100} required />
        </label>
        {(eventMapAvailable || point) && (
          <div className="event-map-picker">
            <div className="event-map-actions">
              {eventMapAvailable && (
                <button type="button" className="button secondary" aria-expanded={showMap}
                  onClick={() => setShowMap((visible) => !visible)}>
                  {showMap ? 'Свернуть карту' : point ? 'Изменить точку на карте' : 'Указать точку на карте'}
                </button>
              )}
              {point && (
                <button type="button" className="text-button" onClick={() => setPoint(null)}>Убрать точку</button>
              )}
            </div>
            <p className="muted" role="status">
              {point && `Выбрана точка ${point.latitude.toFixed(6)}, ${point.longitude.toFixed(6)}`}
            </p>
            {showMap && <EventMap point={point} onPick={setPoint} disabled={busy} />}
          </div>
        )}
        <div className="date-row">
          <label>
            Начало
            <input name="startsAt" type="datetime-local" value={startTime} required onChange={(event) => {
              setStartTime(event.currentTarget.value)
              setOccurrence(0)
            }} />
          </label>
          <label>
            Часовой пояс
            <TimeZoneSelect value={timeZone} initialTimeZone={initial?.timeZone} onChange={(zone) => {
              setTimeZone(zone)
              setOccurrence(0)
            }} />
          </label>
        </div>
        {instants.length > 1 && (
          <label>
            Вариант времени при переводе часов
            <select value={occurrence} onChange={(event) => setOccurrence(Number(event.currentTarget.value))}>
              {instants.map((instant, index) => (
                <option key={instant} value={index}>{utcTime.format(new Date(instant))} UTC</option>
              ))}
            </select>
          </label>
        )}
        <label>
          Описание
          <textarea name="description" rows={3} maxLength={2000} defaultValue={initial?.description ?? ''} />
        </label>
        <label>
          Сайт площадки
          <input name="url" type="url" maxLength={2048} defaultValue={initial?.url ?? ''} placeholder="https://" />
        </label>
        <div className="date-row">
          <label>
            Стоимость на человека
            <input name="estimatedCost" type="number" min="0" max="99999999.99" step="0.01"
              defaultValue={initial?.estimatedCost ?? ''} />
          </label>
          <label>
            Валюта
            <CurrencySelect initialCurrency={initial?.currency} />
          </label>
        </div>
        <div className="form-actions">
          <button type="submit" className="button primary">
            {busy ? 'Сохраняем…' : initial ? 'Сохранить' : 'Создать мероприятие'}
          </button>
          {cancel}
        </div>
      </fieldset>
    </form>
  )
}
