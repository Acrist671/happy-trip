import { useId, useState } from 'react'
import type { ReactNode, SubmitEvent } from 'react'
import { errorMessage, isUnauthorized } from './api'
import type { TripFields } from './api'
import { Notice } from './feedback'
import { createScheduleClock } from './scheduleTime'
import type { OnUnauthorized } from './useResource'

const timeZones = typeof Intl.supportedValuesOf === 'function'
  ? Intl.supportedValuesOf('timeZone')
  : []

function todayInTimeZone(timeZone: string) {
  try {
    return createScheduleClock(timeZone).day(new Date().toISOString())
  } catch (error) {
    if (error instanceof RangeError) return undefined
    throw error
  }
}

function dateMinimum(today: string | undefined, value: string, original?: string) {
  return today && value === original && value < today ? value : today
}

type TripFormProps = {
  initial?: TripFields
  onSave: (fields: TripFields) => Promise<void>
  onUnauthorized: OnUnauthorized
  cancel: ReactNode
}

export function TripForm({ initial, onSave, onUnauthorized, cancel }: TripFormProps) {
  const timeZonesId = useId()
  const [timeZone, setTimeZone] = useState(
    () => initial?.timeZone ?? (Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'),
  )
  const [startDate, setStartDate] = useState(initial?.startDate ?? '')
  const [endDate, setEndDate] = useState(initial?.endDate ?? '')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const today = todayInTimeZone(timeZone.trim())
  const startMinimum = dateMinimum(today, startDate, initial?.startDate)
  const endMinimum = dateMinimum(today, endDate, initial?.endDate)
  const earliestEnd = endMinimum && endMinimum > startDate ? endMinimum : startDate || undefined

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy) return
    const form = new FormData(event.currentTarget)
    const field = (name: keyof TripFields) => String(form.get(name) ?? '').trim()
    const fields: TripFields = {
      title: field('title'),
      city: field('city'),
      timeZone: field('timeZone'),
      startDate: field('startDate'),
      endDate: field('endDate'),
    }
    const today = todayInTimeZone(fields.timeZone)
    if (today && fields.startDate !== initial?.startDate && fields.startDate < today) {
      setError('Дата начала поездки не может быть раньше сегодняшнего дня.')
      return
    }
    if (today && fields.endDate !== initial?.endDate && fields.endDate < today) {
      setError('Дата окончания поездки не может быть раньше сегодняшнего дня.')
      return
    }

    setBusy(true)
    setError('')
    try {
      await onSave(fields)
    } catch (failure) {
      if (isUnauthorized(failure)) onUnauthorized()
      else setError(errorMessage(failure))
    } finally {
      setBusy(false)
    }
  }

  const submitLabel = initial ? 'Сохранить' : 'Создать поездку'
  const pendingLabel = initial ? 'Сохраняем…' : 'Создаём…'

  return (
    <form onSubmit={submit}>
      {error && <Notice>{error}</Notice>}
      <fieldset className="form-fields" disabled={busy}>
        <label>
          Название
          <input name="title" placeholder="Например, выходные в Казани" required maxLength={100}
            defaultValue={initial?.title ?? ''} />
        </label>
        <label>
          Город
          <input name="city" placeholder="Казань" required maxLength={70} defaultValue={initial?.city ?? ''} />
        </label>
        <label>
          Часовой пояс
          <input name="timeZone" list={timeZonesId} required maxLength={40}
            value={timeZone} onInput={(event) => setTimeZone(event.currentTarget.value)} />
          <datalist id={timeZonesId}>
            {timeZones.map((zone) => <option key={zone} value={zone} />)}
          </datalist>
        </label>
        <div className="date-row">
          <label>
            Дата начала
            <input name="startDate" type="date" required value={startDate} min={startMinimum}
              onInput={(event) => setStartDate(event.currentTarget.value)} />
          </label>
          <label>
            Дата окончания
            <input name="endDate" type="date" required min={earliestEnd} value={endDate}
              onInput={(event) => setEndDate(event.currentTarget.value)} />
          </label>
        </div>
        <div className="form-actions">
          <button type="submit" className="button primary">{busy ? pendingLabel : submitLabel}</button>
          {cancel}
        </div>
      </fieldset>
    </form>
  )
}
