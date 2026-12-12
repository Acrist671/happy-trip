import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api, errorMessage, isUnauthorized } from './api'
import type { EventFields, EventSummary, SingleEvent } from './api'
import { EventFacts, eventPath, eventStatusLabels, formatEventTime } from './EventDetails'
import { EventForm } from './EventForm'
import { EventInvitationPanel } from './EventInvitation'
import { EventMap, eventMapAvailable, eventMapLink } from './EventMap'
import { LoadError, Notice } from './feedback'
import { useResource } from './useResource'
import type { OnUnauthorized } from './useResource'

function useEventStartRefresh(startsAt: string | undefined, refresh: () => void) {
  useEffect(() => {
    if (!startsAt) return
    const delay = Date.parse(startsAt) - Date.now()
    if (!Number.isFinite(delay)) return
    // Recheck server time if the device clock reached the start first.
    const wait = delay > 0 ? Math.min(delay + 200, 2_147_483_647) : 10_000
    const timeout = window.setTimeout(refresh, wait)
    return () => window.clearTimeout(timeout)
  }, [startsAt, refresh])
}

type MemberPageProps = {
  currentUserId: string
  onUnauthorized: OnUnauthorized
}

function EventGroup({ label, emptyMessage, events, currentUserId }: {
  label: string
  emptyMessage?: string
  events: EventSummary[]
  currentUserId: string
}) {
  return (
    <section className="event-group" aria-label={label}>
      <h2>{label}</h2>
      {events.length ? (
        <ul className="trips-grid event-grid">
          {events.map((event) => (
            <li key={event.id}>
              <Link className="trip-card" to={eventPath(event.id)}>
                <div className="trip-card-top">
                  <span className="trip-city">{event.venue}</span>
                  <span className="role" data-status={event.status}>{eventStatusLabels[event.status]}</span>
                </div>
                <h3>{event.title}</h3>
                <p className="trip-dates">
                  <time dateTime={event.startsAt}>{formatEventTime(event.startsAt, event.timeZone)}</time>
                </p>
                <span className="card-action">{event.organizerId === currentUserId ? 'Организатор' : 'Участник'}</span>
              </Link>
            </li>
          ))}
        </ul>
      ) : emptyMessage && <p className="empty-state muted">{emptyMessage}</p>}
    </section>
  )
}

export function EventList({ currentUserId, onUnauthorized }: MemberPageProps) {
  const { state, retry } = useResource(api.myEvents, onUnauthorized)
  const events = state.status === 'ready' ? state.value : []
  const upcoming = events.filter((event) => event.status === 'UPCOMING')
  const inProgress = events.filter((event) => event.status === 'STARTED')
  const history = events.filter((event) => event.status === 'COMPLETED' || event.status === 'CANCELLED').reverse()
  useEventStartRefresh(upcoming[0]?.startsAt, retry)

  return (
    <main className="page">
      <section className="event-list-heading">
        <h1>Мои мероприятия</h1>
        <Link to="/events/new" className="button primary">Новое мероприятие</Link>
      </section>
      {state.status === 'loading' && <p className="loading" role="status">Загружаем мероприятия…</p>}
      {state.status === 'error' && <LoadError message={state.message} retry={retry} />}
      {state.status === 'ready' && (
        <>
          {inProgress.length > 0 && <EventGroup label="Сейчас идут" events={inProgress} currentUserId={currentUserId} />}
          <EventGroup label="Предстоящие" emptyMessage="Предстоящих мероприятий пока нет."
            events={upcoming} currentUserId={currentUserId} />
          <EventGroup label="История" emptyMessage="В истории пока нет мероприятий."
            events={history} currentUserId={currentUserId} />
        </>
      )}
    </main>
  )
}

export function CreateEventPage({ onUnauthorized }: Pick<MemberPageProps, 'onUnauthorized'>) {
  const navigate = useNavigate()
  async function create(fields: EventFields) {
    const event = await api.createEvent(fields)
    navigate(eventPath(event.id), { replace: true })
  }
  return (
    <main className="page narrow-page">
      <Link to="/events" className="back-link">Мои мероприятия</Link>
      <section className="panel" aria-labelledby="new-event-heading">
        <h1 id="new-event-heading">Новое мероприятие</h1>
        <EventForm onSave={create} onUnauthorized={onUnauthorized}
          cancel={<Link to="/events" className="button secondary">Отмена</Link>} />
      </section>
    </main>
  )
}

export function EventDetailRoute(props: MemberPageProps) {
  const { eventId } = useParams()
  return eventId && <EventDetail key={eventId} eventId={eventId} {...props} />
}

function EventDetail({ eventId, currentUserId, onUnauthorized }: MemberPageProps & { eventId: string }) {
  const load = useCallback((signal: AbortSignal) => api.event(eventId, signal), [eventId])
  const { state, retry } = useResource(load, onUnauthorized)
  const [updated, setUpdated] = useState<SingleEvent>()
  const [editing, setEditing] = useState(false)
  const [confirmCancel, setConfirmCancel] = useState(false)
  const [changingStatus, setChangingStatus] = useState(false)
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const event = updated ?? (state.status === 'ready' ? state.value : null)
  const point = typeof event?.latitude === 'number' && typeof event.longitude === 'number'
    ? { latitude: event.latitude, longitude: event.longitude } : null
  const isOrganizer = event?.organizerId === currentUserId
  const canManage = isOrganizer && event.status === 'UPCOMING'
  const canComplete = isOrganizer && event.status === 'STARTED'
  const refresh = useCallback(() => {
    setUpdated(undefined)
    retry()
  }, [retry])
  useEventStartRefresh(event?.status === 'UPCOMING' ? event.startsAt : undefined, refresh)

  async function save(fields: EventFields) {
    if (!event || !canManage) return
    const patch = Object.fromEntries(
      (Object.keys(fields) as (keyof EventFields)[])
        .filter((name) => fields[name] !== event[name])
        .map((name) => [name, fields[name]]),
    ) as Partial<EventFields>
    if (Object.keys(patch).length) {
      setUpdated(await api.updateEvent(eventId, patch))
      setMessage('Изменения сохранены.')
    }
    setEditing(false)
  }

  async function changeStatus(action: 'cancel' | 'complete') {
    if (changingStatus || !(action === 'cancel' ? canManage : canComplete)) return
    setChangingStatus(true)
    setError('')
    try {
      const updatedEvent = await (action === 'cancel' ? api.cancelEvent(eventId) : api.completeEvent(eventId))
      setUpdated(updatedEvent)
      setConfirmCancel(false)
      setMessage(action === 'cancel' ? 'Мероприятие отменено.' : 'Мероприятие завершено.')
    } catch (failure) {
      if (isUnauthorized(failure)) onUnauthorized()
      else setError(errorMessage(failure))
    } finally {
      setChangingStatus(false)
    }
  }

  return (
    <main className="page narrow-page">
      <Link to="/events" className="back-link">Мои мероприятия</Link>
      {state.status === 'loading' && <p className="loading" role="status">Загружаем мероприятие…</p>}
      {state.status === 'error' && <LoadError message={state.message} retry={retry} />}
      {event && (
        <>
          <section className="panel trip-detail" aria-labelledby="event-heading">
            <p className="event-status"><span className="role" data-status={event.status}>
              {eventStatusLabels[event.status]}
            </span></p>
            <h1 id="event-heading">{event.title}</h1>
            {editing && canManage ? (
              <EventForm initial={event} onSave={save} onUnauthorized={onUnauthorized}
                cancel={<button type="button" className="button secondary" onClick={() => setEditing(false)}>
                  Отмена
                </button>} />
            ) : (
              <>
                <EventFacts {...event} />
                {point && (eventMapAvailable ? (
                  <div className="event-location"><EventMap point={point} /></div>
                ) : (
                  <a className="event-location back-link" href={eventMapLink(point)}
                    target="_blank" rel="noreferrer">Открыть в Яндекс Картах</a>
                ))}
                {(canManage || canComplete) && (
                  <div className="member-actions">
                    {error && <Notice>{error}</Notice>}
                    {canComplete ? (
                      <button type="button" className="button primary" disabled={changingStatus}
                        onClick={() => void changeStatus('complete')}>
                        {changingStatus ? 'Завершаем…' : 'Завершить мероприятие'}
                      </button>
                    ) : confirmCancel ? (
                      <>
                        <p>Отменить мероприятие? Участники увидят отмену в карточке.</p>
                        <div className="form-actions">
                          <button type="button" className="button event-danger" disabled={changingStatus}
                            onClick={() => void changeStatus('cancel')}>
                            {changingStatus ? 'Отменяем…' : 'Подтвердить отмену'}
                          </button>
                          <button type="button" className="button secondary" disabled={changingStatus} onClick={() => {
                            setConfirmCancel(false)
                            setError('')
                          }}>Оставить мероприятие</button>
                        </div>
                      </>
                    ) : (
                      <div className="form-actions">
                        <button type="button" className="button secondary" onClick={() => {
                          setMessage('')
                          setEditing(true)
                        }}>Редактировать</button>
                        <button type="button" className="button secondary event-cancel"
                          onClick={() => setConfirmCancel(true)}>Отменить мероприятие</button>
                      </div>
                    )}
                  </div>
                )}
                {message && <p className="members-message" role="status">{message}</p>}
              </>
            )}
          </section>
          <section className="panel members-panel" aria-labelledby="event-members-heading">
            <header className="section-heading">
              <h2 id="event-members-heading">Участники ({event.memberCount})</h2>
            </header>
            <ul className="members-list">
              {event.members.map((member) => (
                <li key={member.userId}>
                  <span className="member-name">{member.displayName}</span>
                  {member.userId === event.organizerId && <span className="role">Организатор</span>}
                </li>
              ))}
            </ul>
          </section>
          {canManage && <EventInvitationPanel eventId={eventId} organizerId={event.organizerId}
            startsAt={event.startsAt} timeZone={event.timeZone} onUnauthorized={onUnauthorized} />}
        </>
      )}
    </main>
  )
}
