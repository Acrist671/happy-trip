import { useCallback, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ApiError, api, errorMessage, isUnauthorized } from './api'
import type { CreatedInvitation, User } from './api'
import { EventFacts, eventPath, eventStatusLabels, formatEventTime } from './EventDetails'
import { LoadError, Notice } from './feedback'
import { useResource } from './useResource'
import type { OnUnauthorized } from './useResource'

export function eventInvitationPath(token: string) {
  return '/event-invitations/' + encodeURIComponent(token)
}

type InvitationRouteProps = {
  user: User | null
  checkingSession: boolean
  onUnauthorized: OnUnauthorized
}

export function EventInvitationRoute(props: InvitationRouteProps) {
  const { token } = useParams()
  return token && <EventInvitationPage key={token} token={token} {...props} />
}

function EventInvitationPage({ token, user, checkingSession, onUnauthorized }: InvitationRouteProps & {
  token: string
}) {
  const navigate = useNavigate()
  const load = useCallback((signal: AbortSignal) => api.eventInvitation(token, signal), [token])
  const { state, retry } = useResource(load)
  const [joining, setJoining] = useState(false)
  const [error, setError] = useState('')

  async function join() {
    if (joining) return
    setJoining(true)
    setError('')
    try {
      const { eventId } = await api.acceptEventInvitation(token)
      navigate(eventPath(eventId), { replace: true })
    } catch (failure) {
      if (isUnauthorized(failure)) onUnauthorized()
      else if (failure instanceof ApiError && [404, 409].includes(failure.status)) retry()
      else setError(errorMessage(failure))
    } finally {
      setJoining(false)
    }
  }

  const invitation = state.status === 'ready' ? state.value : null
  return (
    <main className="page narrow-page">
      {state.status === 'loading' && <p className="loading" role="status">Загружаем приглашение…</p>}
      {state.status === 'error' && <LoadError message={state.message} retry={retry} />}
      {invitation && (
        <section className="panel trip-detail invite-preview" aria-labelledby="event-invite-heading">
          <p className="detail-city">Приглашение на мероприятие</p>
          <p className="event-status"><span className="role" data-status={invitation.status}>
            {eventStatusLabels[invitation.status]}
          </span></p>
          <h1 id="event-invite-heading">{invitation.title}</h1>
          <EventFacts {...invitation} />
          {error && <Notice>{error}</Notice>}
          {invitation.status === 'UPCOMING' && (
            <div className="invite-actions">
              {checkingSession ? <p className="muted" role="status">Проверяем сессию…</p>
                : user ? (
                  <button type="button" className="button primary" disabled={joining} onClick={join}>
                    {joining ? 'Вступаем…' : 'Вступить в мероприятие'}
                  </button>
                ) : (
                  <Link to={eventInvitationPath(token) + '/login'} className="button primary">
                    Войти, чтобы вступить
                  </Link>
                )}
            </div>
          )}
        </section>
      )}
    </main>
  )
}

type SavedLink = Pick<CreatedInvitation, 'id' | 'token'>

function readSavedLink(key: string): SavedLink | null {
  try {
    const value = JSON.parse(sessionStorage.getItem(key) ?? 'null') as Partial<SavedLink> | null
    return value && typeof value.id === 'string' && typeof value.token === 'string'
      ? { id: value.id, token: value.token }
      : null
  } catch {
    return null
  }
}

export function EventInvitationPanel({ eventId, organizerId, startsAt, timeZone, onUnauthorized }: {
  eventId: string
  organizerId: string
  startsAt: string
  timeZone: string
  onUnauthorized: OnUnauthorized
}) {
  const storageKey = 'happy-trip:event-invitation:' + organizerId + ':' + eventId
  const [savedLink, setSavedLink] = useState(() => readSavedLink(storageKey))
  const [pending, setPending] = useState<'create' | 'revoke' | null>(null)
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const load = useCallback((signal: AbortSignal) => api.activeEventInvitation(eventId, signal), [eventId])
  const { state, retry } = useResource(load, onUnauthorized)
  const active = state.status === 'ready' ? state.value : null
  const url = active && savedLink?.id === active.id
    ? new URL(eventInvitationPath(savedLink.token), window.location.origin).href
    : ''

  function remember(link: SavedLink | null) {
    setSavedLink(link)
    try {
      if (link) sessionStorage.setItem(storageKey, JSON.stringify({ id: link.id, token: link.token }))
      else sessionStorage.removeItem(storageKey)
    } catch {
      // The current page can still hold and copy the link.
    }
  }

  async function change(action: 'create' | 'revoke') {
    if (pending) return
    setPending(action)
    setError('')
    setMessage('')
    try {
      if (action === 'create') {
        remember(await api.createEventInvitation(eventId))
      } else if (active) {
        await api.revokeEventInvitation(eventId, active.id)
        remember(null)
        setMessage('Ссылка отозвана.')
      }
      retry()
    } catch (failure) {
      if (isUnauthorized(failure)) onUnauthorized()
      else {
        setError(errorMessage(failure))
        if (failure instanceof ApiError && [404, 409].includes(failure.status)) retry()
      }
    } finally {
      setPending(null)
    }
  }

  async function copy() {
    try {
      await navigator.clipboard.writeText(url)
      setMessage('Ссылка скопирована.')
    } catch {
      setMessage('Выделите ссылку и скопируйте её вручную.')
    }
  }

  return (
    <section className="panel invitation-panel" aria-labelledby="event-invitation-panel-heading">
      <h2 id="event-invitation-panel-heading">Приглашение</h2>
      {error && <Notice>{error}</Notice>}
      {state.status === 'loading' && <p className="muted" role="status">Проверяем приглашение…</p>}
      {state.status === 'error' && <LoadError message={state.message} retry={retry} />}
      {state.status === 'ready' && (
        active ? (
          <>
            {url ? (
              <div className="form-fields">
                <label>
                  Ссылка для приглашения
                  <input type="text" readOnly value={url} onFocus={(event) => event.currentTarget.select()} />
                </label>
              </div>
            ) : <p>Приглашение активно. Чтобы получить новую ссылку, отзовите текущую.</p>}
            <p className="muted">Действует до {formatEventTime(startsAt, timeZone)}.</p>
            <div className="invite-actions">
              {url && <button type="button" className="button primary" disabled={pending !== null} onClick={copy}>
                Скопировать ссылку
              </button>}
              <button type="button" className="button secondary" disabled={pending !== null}
                onClick={() => void change('revoke')}>
                {pending === 'revoke' ? 'Отзываем…' : 'Отозвать ссылку'}
              </button>
            </div>
          </>
        ) : (
          <button type="button" className="button primary" disabled={pending !== null}
            onClick={() => void change('create')}>
            {pending === 'create' ? 'Создаём ссылку…' : 'Создать ссылку'}
          </button>
        )
      )}
      <p className="invite-message" role="status">{message}</p>
    </section>
  )
}
