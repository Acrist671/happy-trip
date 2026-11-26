import { useCallback, useMemo, useState } from 'react'
import type { SubmitEvent } from 'react'
import { Link } from 'react-router'
import { api, errorMessage, isUnauthorized } from './api'
import type { ScheduleItem, Trip } from './api'
import { LoadError, Notice } from './feedback'
import { ideaPath } from './Ideas'
import { createScheduleClock, formatScheduleDay } from './scheduleTime'
import type { ScheduleClock, ScheduleTimeInput } from './scheduleTime'
import { useResource } from './useResource'
import type { OnUnauthorized } from './useResource'

type TripScheduleProps = {
  trip: Trip
  isOrganizer: boolean
  onUnauthorized: OnUnauthorized
}

export function TripSchedule(props: TripScheduleProps) {
  const { trip, onUnauthorized } = props
  const load = useCallback((signal: AbortSignal) => api.schedule(trip.id, signal), [trip.id])
  const { state, retry } = useResource(load, onUnauthorized)
  const clock = useMemo(() => {
    try {
      return createScheduleClock(trip.timeZone)
    } catch (error) {
      if (!(error instanceof RangeError)) throw error
      return null
    }
  }, [trip.timeZone])

  return (
    <section className="panel schedule-panel" aria-labelledby="schedule-heading">
      <h2 id="schedule-heading">Расписание</h2>
      {!clock ? <Notice>Браузер не поддерживает часовой пояс этой поездки.</Notice> : (
        <>
          {state.status === 'loading' && <p className="loading" role="status">Загружаем расписание…</p>}
          {state.status === 'error' && <LoadError message={state.message} retry={retry} />}
          {state.status === 'ready' && <ScheduleContent {...props} initial={state.value} clock={clock} />}
        </>
      )}
    </section>
  )
}

type ScheduleAction =
  | { kind: 'add' }
  | { kind: 'edit' | 'remove'; id: string }

function ScheduleContent({ initial, trip, isOrganizer, clock, onUnauthorized }: TripScheduleProps & {
  initial: ScheduleItem[]
  clock: ScheduleClock
}) {
  const [items, setItems] = useState(initial)
  const [action, setAction] = useState<ScheduleAction | null>(null)
  const [removing, setRemoving] = useState(false)
  const [removeError, setRemoveError] = useState('')
  const editingId = action?.kind === 'edit' ? action.id : null
  const removeId = action?.kind === 'remove' ? action.id : null
  const adding = action?.kind === 'add'
  const days = new Map<string, ScheduleItem[]>()
  for (const item of items) {
    const day = clock.day(item.startsAt)
    const group = days.get(day)
    if (group) group.push(item)
    else days.set(day, [item])
  }

  function saveItem(item: ScheduleItem) {
    setItems((current) => [...current.filter(({ id }) => id !== item.id), item]
      .sort((a, b) => Date.parse(a.startsAt) - Date.parse(b.startsAt)))
    setAction(null)
  }

  function changeAction(next: ScheduleAction | null) {
    setRemoveError('')
    setAction(next)
  }

  async function removeItem(id: string) {
    if (removing) return
    setRemoving(true)
    setRemoveError('')
    try {
      await api.deleteScheduleItem(trip.id, id)
      setItems((current) => current.filter((item) => item.id !== id))
      setAction(null)
    } catch (error) {
      if (isUnauthorized(error)) onUnauthorized()
      else setRemoveError(errorMessage(error))
    } finally {
      setRemoving(false)
    }
  }

  return (
    <>
      {isOrganizer && editingId === null && (adding ? (
        <AddScheduleItem trip={trip} clock={clock} items={items} onUnauthorized={onUnauthorized}
          onSaved={saveItem} onCancel={() => changeAction(null)} />
      ) : (
        <div className="schedule-controls">
          <button type="button" className="button secondary" disabled={removing}
            onClick={() => changeAction({ kind: 'add' })}>
            Добавить идею в расписание
          </button>
        </div>
      ))}
      {items.length === 0 && <p className="muted schedule-empty">В расписании пока ничего нет.</p>}
      {[...days].map(([day, group]) => (
        <div className="schedule-day" key={day}>
          <h3>{formatScheduleDay(day)}</h3>
          <ul className="schedule-list">
            {group.map((item) => {
              const endDay = clock.day(item.endsAt)
              return (
                <li className="schedule-item" key={item.id}>
                  <div className="schedule-item-heading">
                    <span className="schedule-time">
                      <time dateTime={item.startsAt}>{clock.time(item.startsAt)}</time>
                      {' – '}
                      <time dateTime={item.endsAt}>
                        {clock.time(item.endsAt)}
                        {endDay !== day && <span className="schedule-end-day"> ({formatScheduleDay(endDay)})</span>}
                      </time>
                    </span>
                    <Link className="schedule-idea" to={ideaPath(trip.id, item.ideaId)}>{item.ideaTitle}</Link>
                    {isOrganizer && !adding && editingId === null && removeId !== item.id && (
                      <div className="schedule-item-actions">
                        <button type="button" className="text-button" disabled={removing}
                          onClick={() => changeAction({ kind: 'edit', id: item.id })}>Перенести</button>
                        <button type="button" className="text-button schedule-remove" disabled={removing}
                          onClick={() => changeAction({ kind: 'remove', id: item.id })}>Убрать из расписания</button>
                      </div>
                    )}
                  </div>
                  {isOrganizer && editingId === item.id && (
                    <div className="schedule-compose">
                      <h3>Перенести «{item.ideaTitle}»</h3>
                      <ScheduleEditor trip={trip} clock={clock} item={item} onUnauthorized={onUnauthorized}
                        onSaved={saveItem} onCancel={() => changeAction(null)} />
                    </div>
                  )}
                  {isOrganizer && removeId === item.id && (
                    <div className="idea-confirm">
                      <p>Убрать идею из расписания? Голосование откроется снова.</p>
                      {removeError && <Notice>{removeError}</Notice>}
                      <div className="form-actions">
                        <button type="button" className="button danger" disabled={removing}
                          onClick={() => void removeItem(item.id)}>{removing ? 'Убираем…' : 'Да, убрать'}</button>
                        <button type="button" className="button secondary" disabled={removing}
                          onClick={() => changeAction(null)}>Отмена</button>
                      </div>
                    </div>
                  )}
                </li>
              )
            })}
          </ul>
        </div>
      ))}
    </>
  )
}

type ScheduleEditorContext = {
  trip: Trip
  clock: ScheduleClock
  onUnauthorized: OnUnauthorized
  onSaved: (item: ScheduleItem) => void
  onCancel: () => void
}

function AddScheduleItem({ items, ...props }: ScheduleEditorContext & {
  items: ScheduleItem[]
}) {
  const { trip, onUnauthorized, onCancel } = props
  const load = useCallback((signal: AbortSignal) => api.ideas(trip.id, signal), [trip.id])
  const { state, retry } = useResource(load, onUnauthorized)
  const scheduledIds = new Set(items.map((item) => item.ideaId))
  const options = state.status === 'ready'
    ? state.value.filter((idea) => !idea.scheduled && !scheduledIds.has(idea.id))
    : []

  return (
    <div className="schedule-compose">
      <h3>Добавить идею</h3>
      {state.status === 'loading' && <p className="loading" role="status">Загружаем идеи…</p>}
      {state.status === 'error' && <LoadError message={state.message} retry={retry} />}
      {options.length ? <ScheduleEditor {...props} options={options} /> : (
        <>
          {state.status === 'ready' && <p className="muted">Все идеи уже в расписании или их пока нет.</p>}
          <button type="button" className="button secondary" onClick={onCancel}>Отмена</button>
        </>
      )}
    </div>
  )
}

type ScheduleEditorProps = ScheduleEditorContext & (
  | { item: ScheduleItem; options?: never }
  | { item?: never; options: { id: string; title: string }[] }
)

function ScheduleEditor({ trip, clock, item, options, onUnauthorized, onSaved, onCancel }: ScheduleEditorProps) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const startInput = item && clock.toInput(item.startsAt)
  const endInput = item && clock.toInput(item.endsAt)

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy) return

    const form = new FormData(event.currentTarget)
    const getInstant = (name: string, initial: ScheduleTimeInput | undefined) => {
      const value = String(form.get(name) ?? '')
      const occurrence = Number(form.get(name + 'Occurrence') ?? 0)
      if (initial && initial.value === value && initial.occurrence === occurrence) {
        return initial.instant
      }
      return clock.toInstants(value)[occurrence]
    }
    const startsAt = getInstant('start', startInput)
    const endsAt = getInstant('end', endInput)
    if (!startsAt || !endsAt) {
      setError('Указанного местного времени нет из-за перевода часов. Выберите другое время.')
      return
    }
    if (Date.parse(endsAt) <= Date.parse(startsAt)) {
      setError('Время окончания должно быть позже времени начала.')
      return
    }

    const times = { startsAt, endsAt }
    setBusy(true)
    setError('')
    try {
      const saved = item
        ? await api.updateScheduleItem(trip.id, item.id, times)
        : await api.createScheduleItem(trip.id, { ...times, ideaId: String(form.get('ideaId')) })
      onSaved(saved)
    } catch (failure) {
      if (isUnauthorized(failure)) onUnauthorized()
      else setError(errorMessage(failure))
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit}>
      {error && <Notice>{error}</Notice>}
      <fieldset className="form-fields" disabled={busy}>
        {options && (
          <label>
            Идея
            <select name="ideaId" defaultValue="" required>
              <option value="" disabled>Выберите идею</option>
              {options.map((idea) => <option key={idea.id} value={idea.id}>{idea.title}</option>)}
            </select>
          </label>
        )}
        <p className="muted schedule-zone">Время по часовому поясу поездки ({trip.timeZone}).</p>
        <div className="date-row">
          <ScheduleTimeField clock={clock} name="start" label="Начало" initial={startInput} />
          <ScheduleTimeField clock={clock} name="end" label="Окончание" initial={endInput} />
        </div>
        <div className="form-actions">
          <button type="submit" className="button primary">
            {busy ? 'Сохраняем…' : item ? 'Сохранить' : 'Добавить в расписание'}
          </button>
          <button type="button" className="button secondary" onClick={onCancel}>Отмена</button>
        </div>
      </fieldset>
    </form>
  )
}

function ScheduleTimeField({ clock, name, label, initial }: {
  clock: ScheduleClock
  name: string
  label: string
  initial?: ScheduleTimeInput
}) {
  const [value, setValue] = useState(initial?.value ?? '')
  const initialOccurrence = initial?.value === value ? initial.occurrence : 0
  const instants = clock.toInstants(value)

  return (
    <div className="schedule-time-field">
      <label>
        {label}
        <input type="datetime-local" name={name} required value={value}
          onInput={(event) => setValue(event.currentTarget.value)} />
      </label>
      {instants.length > 1 && (
        <label>
          {label} при переводе часов
          <select name={name + 'Occurrence'} key={value} defaultValue={String(initialOccurrence)}>
            <option value="0">Первое вхождение</option>
            <option value="1">Второе вхождение</option>
          </select>
        </label>
      )}
    </div>
  )
}
