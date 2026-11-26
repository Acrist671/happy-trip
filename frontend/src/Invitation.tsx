import { useCallback, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ApiError, api, errorMessage, isUnauthorized } from './api'
import type { CreatedInvitation, User } from './api'
import { LoadError, Notice } from './feedback'
import { formatDates } from './tripDates'
import { useResource } from './useResource'
import type { OnUnauthorized } from './useResource'

export function invitationPath(token: string) {
  return '/invitations/' + encodeURIComponent(token)
}

type InvitationRouteProps = {
  user: User | null
  checkingSession: boolean
  onUnauthorized: OnUnauthorized
}

export function InvitationRoute(props: InvitationRouteProps) {
  const { token } = useParams<{ token: string }>()
  return token && <InvitationPage key={token} token={token} {...props} />
}

function InvitationPage({ token, user, checkingSession, onUnauthorized }: InvitationRouteProps & {
  token: string
}) {
  const navigate = useNavigate()
  const load = useCallback((signal: AbortSignal) => api.invitation(token, signal), [token])
  const { state, retry } = useResource(load)
  const [joining, setJoining] = useState(false)
  const [error, setError] = useState('')

  async function join() {
    if (joining) return
    setJoining(true)
    setError('')

    try {
      const { tripId } = await api.acceptInvitation(token)
      navigate('/trips/' + encodeURIComponent(tripId), { replace: true })
    } catch (failure) {
      if (isUnauthorized(failure)) onUnauthorized()
      else if (failure instanceof ApiError && failure.status === 404) retry()
      else setError(errorMessage(failure))
    } finally {
      setJoining(false)
    }
  }

  return (
    <main className="page narrow-page">
      {state.status === 'loading' && <p className="loading" role="status">Загружаем приглашение…</p>}
      {state.status === 'error' && <LoadError message={state.message} retry={retry} />}
      {state.status === 'ready' && (
        <section className="panel trip-detail invite-preview" aria-labelledby="invite-heading">
          <p className="detail-city">Приглашение в поездку</p>
          <h1 id="invite-heading">{state.value.title}</h1>
          <dl>
            <div><dt>Город</dt><dd>{state.value.city}</dd></div>
            <div><dt>Даты поездки</dt><dd>{formatDates(state.value)}</dd></div>
          </dl>
          {error && <Notice>{error}</Notice>}
          <div className="invite-actions">
            {checkingSession ? <p className="muted" role="status">Проверяем сессию…</p>
              : user ? (
                <button type="button" className="button primary" disabled={joining} onClick={join}>
                  {joining ? 'Вступаем…' : 'Вступить в поездку'}
                </button>
              ) : (
                <Link to={invitationPath(token) + '/login'} className="button primary">
                  Войти, чтобы вступить
                </Link>
              )}
          </div>
        </section>
      )}
    </main>
  )
}

const expiryDate = new Intl.DateTimeFormat('ru-RU', { dateStyle: 'long', timeStyle: 'short' })
const isLoopback = ['localhost', '127.0.0.1', '[::1]'].includes(window.location.hostname)

export function TripInvitationPanel({ tripId, onUnauthorized }: {
  tripId: string
  onUnauthorized: OnUnauthorized
}) {
  const [invitation, setInvitation] = useState<CreatedInvitation | null>(null)
  const [pending, setPending] = useState<'create' | 'revoke' | null>(null)
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const url = invitation ? new URL(invitationPath(invitation.token), window.location.origin).href : ''

  function reportFailure(failure: unknown) {
    if (isUnauthorized(failure)) onUnauthorized()
    else setError(errorMessage(failure))
  }

  async function create() {
    if (pending || invitation) return
    setPending('create')
    setError('')
    setMessage('')

    try {
      setInvitation(await api.createInvitation(tripId))
    } catch (failure) {
      reportFailure(failure)
    } finally {
      setPending(null)
    }
  }

  async function copy() {
    setError('')
    setMessage('')

    try {
      await navigator.clipboard.writeText(url)
      setMessage('Ссылка скопирована.')
    } catch {
      setMessage('Выделите ссылку и скопируйте её вручную.')
    }
  }

  async function revoke() {
    if (!invitation || pending) return
    setPending('revoke')
    setError('')
    setMessage('')

    try {
      await api.revokeInvitation(tripId, invitation.id)
      setInvitation(null)
      setMessage('Ссылка отозвана.')
    } catch (failure) {
      reportFailure(failure)
    } finally {
      setPending(null)
    }
  }

  return (
    <section className="panel invitation-panel" aria-labelledby="invite-panel-heading">
      <h2 id="invite-panel-heading">Приглашения</h2>
      {error && <Notice>{error}</Notice>}
      {invitation ? (
        <>
          <div className="form-fields">
            <label>
              Ссылка для приглашения
              <input type="text" readOnly value={url} onFocus={(event) => event.currentTarget.select()} />
            </label>
          </div>
          <p className="muted">Действует до {expiryDate.format(new Date(invitation.expiresAt))}.</p>
          {isLoopback && <p className="muted">Локальная ссылка открывается только на этом компьютере.</p>}
          <div className="invite-actions">
            <button type="button" className="button primary" disabled={pending !== null} onClick={copy}>
              Скопировать ссылку
            </button>
            <button type="button" className="button secondary" disabled={pending !== null} onClick={revoke}>
              {pending === 'revoke' ? 'Отзываем…' : 'Отозвать ссылку'}
            </button>
          </div>
        </>
      ) : (
        <button type="button" className="button primary" disabled={pending !== null} onClick={create}>
          {pending === 'create' ? 'Создаём ссылку…' : 'Создать ссылку'}
        </button>
      )}
      <div className="invite-message" role="status">{message}</div>
    </section>
  )
}
