import { useState } from 'react'
import type { ReactNode, SubmitEvent } from 'react'
import { errorMessage, isUnauthorized } from './api'
import type { EventFields } from './api'
import {
  commonCurrencies, currencyLabel, otherCurrencies, russianTimeZones, timeZoneLabel, worldTimeZones,
} from './eventFormOptions'
import { Notice } from './feedback'
import { createScheduleClock } from './scheduleTime'
import type { OnUnauthorized } from './useResource'

const deviceTimeZone = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'
const utcTime = new Intl.DateTimeFormat('ru-RU', { timeZone: 'UTC', hour: '2-digit', minute: '2-digit' })

function scheduleClock(timeZone: string) {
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
  const [timeZone, setTimeZone] = useState(initial?.timeZone ?? deviceTimeZone)
  const extraTimeZones = [...new Set([deviceTimeZone, initial?.timeZone])].filter(
    (zone): zone is string => zone !== undefined && zone !== 'UTC'
      && !russianTimeZones.includes(zone) && !worldTimeZones.includes(zone),
  )
  const savedCurrency = initial?.currency
  const extraCurrency = savedCurrency && !commonCurrencies.includes(savedCurrency) && !otherCurrencies.includes(savedCurrency)
    ? savedCurrency : null
  const [startTime, setStartTime] = useState(original?.value ?? '')
  const [occurrence, setOccurrence] = useState(original?.occurrence ?? 0)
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
            <select name="timeZone" value={timeZone} required onChange={(event) => {
              setTimeZone(event.currentTarget.value)
              setOccurrence(0)
            }}>
              <option value="UTC">UTC</option>
              {extraTimeZones.map((zone) => <option key={zone} value={zone}>{timeZoneLabel(zone)}</option>)}
              <optgroup label="Россия">
                {russianTimeZones.map((zone) => <option key={zone} value={zone}>{timeZoneLabel(zone)}</option>)}
              </optgroup>
              <optgroup label="Другие города">
                {worldTimeZones.map((zone) => <option key={zone} value={zone}>{timeZoneLabel(zone)}</option>)}
              </optgroup>
            </select>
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
            <select name="currency" defaultValue={savedCurrency ?? ''}>
              <option value="">Не выбрана</option>
              {extraCurrency && <option value={extraCurrency}>{currencyLabel(extraCurrency)}</option>}
              <optgroup label="Часто используемые">
                {commonCurrencies.map((code) => <option key={code} value={code}>{currencyLabel(code)}</option>)}
              </optgroup>
              {otherCurrencies.length > 0 && (
                <optgroup label="Другие валюты">
                  {otherCurrencies.map((code) => <option key={code} value={code}>{currencyLabel(code)}</option>)}
                </optgroup>
              )}
            </select>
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
