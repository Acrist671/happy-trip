import { useCallback, useEffect, useState } from 'react'
import type { ReactNode, SubmitEvent } from 'react'
import { Link, NavLink, Navigate, Route, Routes, useLocation, useNavigate, useParams, useSearchParams } from 'react-router'
import { api, errorMessage, isUnauthorized } from './api'
import type { Membership, Trip, TripFields, User } from './api'
import { EventInvitationRoute, eventInvitationPath } from './EventInvitation'
import { CreateEventPage, EventDetailRoute, EventList } from './Events'
import { InvitationRoute, TripInvitationPanel, invitationPath } from './Invitation'
import { IdeaRoute, TripIdeas } from './Ideas'
import { LoadError, Notice } from './feedback'
import { formatDates } from './tripDates'
import { TripForm } from './TripForm'
import { TripMembers } from './TripMembers'
import { TripSchedule } from './TripSchedule'
import { useResource } from './useResource'
import type { OnUnauthorized } from './useResource'

function textField(form: FormData, name: string) {
  return form.get(name)?.toString() ?? ''
}

function Brand() {
  return (
    <Link className="brand" to="/" aria-label="Happy Trip — главная">
      <span className="brand-mark" aria-hidden="true">✦</span>
      <span>Happy Trip</span>
    </Link>
  )
}

type AuthPageProps = {
  onSignIn: (user: User) => void
  sessionMessage: string
  returnPath?: string
}

function AuthPage({ onSignIn, sessionMessage, returnPath }: AuthPageProps) {
  const [registering, setRegistering] = useState(false)
  const [email, setEmail] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  function switchMode() {
    setRegistering((value) => !value)
    setError('')
  }

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy) return
    const form = new FormData(event.currentTarget)
    const credentials = { email: email.trim(), password: textField(form, 'password') }
    setBusy(true)
    setError('')

    try {
      if (registering) {
        await api.register({ ...credentials, displayName: textField(form, 'displayName').trim() })
        setRegistering(false)
      }
      await api.login(credentials)
      onSignIn(await api.getCurrentUser())
    } catch (failure) {
      setError(errorMessage(failure))
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="auth-layout">
      <section className="auth-image" aria-labelledby="welcome-heading">
        <div className="auth-image-copy">
          <h2 id="welcome-heading">Хорошие поездки начинаются вместе.</h2>
          <p>Соберите планы своей компании в одном месте.</p>
        </div>
      </section>

      <section className="auth-panel" aria-labelledby="auth-heading">
        <div className="auth-content">
          {returnPath && <Link className="back-link" to={returnPath}>К приглашению</Link>}
          <h1 id="auth-heading">{registering ? 'Создать аккаунт' : 'Войти'}</h1>
          <p className="muted">
            {registering ? 'Планируйте встречи и поездки с друзьями.' : 'Откройте свои поездки и мероприятия.'}
          </p>
          {(error || sessionMessage) && <Notice>{error || sessionMessage}</Notice>}
          <form onSubmit={submit}>
            <fieldset className="form-fields" disabled={busy}>
              {registering && (
                <label>
                  Имя
                  <input name="displayName" autoComplete="name" required maxLength={50} />
                </label>
              )}
              <label>
                Почта
                <input name="email" type="email" autoComplete="email" placeholder="you@example.com"
                  required maxLength={100} value={email} onChange={(event) => setEmail(event.target.value)} />
              </label>
              <label>
                Пароль
                <input name="password" type="password" required minLength={registering ? 8 : undefined}
                  autoComplete={registering ? 'new-password' : 'current-password'} />
                {registering && <small>Минимум 8 символов</small>}
              </label>
              <button type="submit" className="button primary">
                {busy ? (registering ? 'Создаём аккаунт…' : 'Входим…')
                  : (registering ? 'Зарегистрироваться' : 'Войти')}
              </button>
            </fieldset>
          </form>
          <p className="auth-switch">
            {registering ? 'Уже есть аккаунт?' : 'Ещё нет аккаунта?'}{' '}
            <button type="button" className="text-button" disabled={busy} onClick={switchMode}>
              {registering ? 'Войти' : 'Зарегистрироваться'}
            </button>
          </p>
        </div>
      </section>
    </main>
  )
}

function TripCard({ membership }: { membership: Membership }) {
  const { trip, role } = membership

  return (
    <Link className="trip-card" to={'/trips/' + trip.id}>
      <div className="trip-card-top">
        <span className="trip-city">{trip.city}</span>
        <span className="role">{role === 'ORGANIZER' ? 'Организатор' : 'Участник'}</span>
      </div>
      <h2>{trip.title}</h2>
      <p className="trip-dates">{formatDates(trip)}</p>
      <span className="card-action">Открыть поездку</span>
    </Link>
  )
}

function TripList({ onUnauthorized }: { onUnauthorized: OnUnauthorized }) {
  const location = useLocation()
  const tripNotice = (location.state as { tripNotice?: string } | null)?.tripNotice
  const { state, retry } = useResource(api.myTrips, onUnauthorized)

  return (
    <main className="page">
      <section className="list-hero">
        <div>
          <h1>Мои поездки</h1>
          <p>Все поездки, в которых вы участвуете.</p>
          <Link to="/trips/new" className="button accent">Новая поездка</Link>
        </div>
      </section>
      {tripNotice && <p className="trip-list-message" role="status">{tripNotice}</p>}
      {state.status === 'loading' && <p className="loading" role="status">Загружаем поездки…</p>}
      {state.status === 'error' && <LoadError message={state.message} retry={retry} />}
      {state.status === 'ready' && (
        state.value.length ? (
          <ul className="trips-grid">
            {state.value.map((membership) => (
              <li key={membership.trip.id}><TripCard membership={membership} /></li>
            ))}
          </ul>
        ) : (
          <section className="empty-state">
            <h2>Пока нет поездок</h2>
            <p>Создайте поездку, чтобы начать планировать.</p>
          </section>
        )
      )}
    </main>
  )
}

function CreateTripPage({ onUnauthorized }: { onUnauthorized: OnUnauthorized }) {
  const navigate = useNavigate()

  async function create(fields: TripFields) {
    const trip = await api.createTrip(fields)
    navigate('/trips/' + trip.id, { replace: true })
  }

  return (
    <main className="page narrow-page">
      <Link className="back-link" to="/">Мои поездки</Link>
      <section className="panel" aria-labelledby="create-heading">
        <h1 id="create-heading">Новая поездка</h1>
        <TripForm onSave={create} onUnauthorized={onUnauthorized}
          cancel={<Link to="/" className="button secondary">Отмена</Link>} />
      </section>
    </main>
  )
}

type TripDetailRouteProps = {
  currentUserId: string
  onUnauthorized: OnUnauthorized
}

function TripDetail({ currentUserId, onUnauthorized, tripId }: TripDetailRouteProps & { tripId: string }) {
  const [searchParams] = useSearchParams()
  const [organizerFromMembers, setOrganizerFromMembers] = useState<boolean>()
  const [editing, setEditing] = useState(false)
  const [updatedTrip, setUpdatedTrip] = useState<Trip>()
  const [saved, setSaved] = useState(false)
  const tab = searchParams.get('tab')
  const activeTab = tab === 'schedule' || tab === 'members' ? tab : 'ideas'

  const load = useCallback(async (signal: AbortSignal) => {
    const [trip, memberships] = await Promise.all([
      api.trip(tripId, signal),
      api.myTrips(signal),
    ])
    const isOrganizer = memberships.some((membership) =>
      membership.trip.id === tripId && membership.role === 'ORGANIZER',
    )
    return { trip, isOrganizer }
  }, [tripId])
  const { state, retry } = useResource(load, onUnauthorized)
  const detail = state.status === 'ready' ? state.value : null
  const isOrganizer = organizerFromMembers ?? detail?.isOrganizer ?? false
  const trip = updatedTrip ?? detail?.trip

  async function save(fields: TripFields) {
    if (!trip || !isOrganizer) return
    const patch: Partial<TripFields> = {}
    for (const key of Object.keys(fields) as (keyof TripFields)[]) {
      if (fields[key] !== trip[key].trim()) patch[key] = fields[key]
    }

    if (Object.keys(patch).length > 0) {
      setUpdatedTrip(await api.updateTrip(tripId, patch))
      setSaved(true)
    }
    setEditing(false)
  }

  return (
    <main className="page narrow-page">
      <Link className="back-link" to="/">Мои поездки</Link>
      {state.status === 'loading' && <p className="loading" role="status">Загружаем поездку…</p>}
      {state.status === 'error' && <LoadError message={state.message} retry={retry} />}
      {detail && trip && (
        <>
          <section className="panel trip-detail">
            <p className="detail-city">{trip.city}</p>
            <h1>{trip.title}</h1>
            {editing && isOrganizer ? (
              <TripForm initial={trip} onSave={save} onUnauthorized={onUnauthorized}
                cancel={
                  <button type="button" className="button secondary" onClick={() => setEditing(false)}>
                    Отмена
                  </button>
                } />
            ) : (
              <>
                <dl>
                  <div><dt>Даты поездки</dt><dd>{formatDates(trip)}</dd></div>
                  <div><dt>Часовой пояс</dt><dd>{trip.timeZone}</dd></div>
                </dl>
                {isOrganizer && (
                  <div className="form-actions trip-edit-actions">
                    <button type="button" className="button secondary" onClick={() => {
                      setSaved(false)
                      setEditing(true)
                    }}>Редактировать поездку</button>
                    {saved && <p className="muted" role="status">Изменения сохранены.</p>}
                  </div>
                )}
              </>
            )}
          </section>
          <nav className="trip-tabs" aria-label="Разделы поездки">
            <Link to="." aria-current={activeTab === 'ideas' ? 'page' : undefined}>Идеи</Link>
            <Link to="?tab=members" aria-current={activeTab === 'members' ? 'page' : undefined}>
              Участники
            </Link>
            <Link to="?tab=schedule" aria-current={activeTab === 'schedule' ? 'page' : undefined}>
              Расписание
            </Link>
          </nav>
          {activeTab === 'members' && (
            <TripMembers tripId={tripId} currentUserId={currentUserId} onUnauthorized={onUnauthorized}
              onOrganizerChange={setOrganizerFromMembers} />
          )}
          {activeTab === 'schedule' && (
            <TripSchedule trip={trip} isOrganizer={isOrganizer} onUnauthorized={onUnauthorized} />
          )}
          {activeTab === 'ideas' && <TripIdeas tripId={tripId} onUnauthorized={onUnauthorized} />}
          {isOrganizer && <TripInvitationPanel tripId={tripId} onUnauthorized={onUnauthorized} />}
        </>
      )}
    </main>
  )
}

function TripDetailRoute(props: TripDetailRouteProps) {
  const { tripId } = useParams<{ tripId: string }>()
  return tripId && <TripDetail key={tripId} tripId={tripId} {...props} />
}

function CheckingSession() {
  return <main className="page"><p className="loading" role="status">Проверяем сессию…</p></main>
}

function InvitationLoginRoute({ user, checkingSession, getInvitationPath = invitationPath, ...auth }: AuthPageProps & {
  user: User | null
  checkingSession: boolean
  getInvitationPath?: (token: string) => string
}) {
  const { token } = useParams<{ token: string }>()
  if (!token) return <Navigate to="/" replace />
  if (checkingSession) return <CheckingSession />

  const returnPath = getInvitationPath(token)
  return user
    ? <Navigate to={returnPath} replace />
    : <AuthPage {...auth} returnPath={returnPath} />
}

export default function App() {
  const navigate = useNavigate()
  const [user, setUser] = useState<User | null>(null)
  const [checkingSession, setCheckingSession] = useState(true)
  const [signingOut, setSigningOut] = useState(false)
  const [sessionMessage, setSessionMessage] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    api.getCurrentUser(controller.signal).then((currentUser) => {
      if (!controller.signal.aborted) setUser(currentUser)
    }).catch((error: unknown) => {
      if (!controller.signal.aborted && !isUnauthorized(error)) {
        setSessionMessage(errorMessage(error))
      }
    }).finally(() => {
      if (!controller.signal.aborted) setCheckingSession(false)
    })

    return () => controller.abort()
  }, [])

  const sessionExpired = useCallback(() => {
    setUser(null)
    setSessionMessage('Сессия закончилась. Войдите снова, чтобы продолжить.')
  }, [])

  function signIn(nextUser: User) {
    setUser(nextUser)
    setSessionMessage('')
  }

  async function signOut() {
    setSigningOut(true)
    setSessionMessage('')

    try {
      await api.logout()
      setUser(null)
      navigate('/', { replace: true })
    } catch (error) {
      if (isUnauthorized(error)) {
        setUser(null)
        navigate('/', { replace: true })
      } else {
        setSessionMessage(errorMessage(error))
      }
    } finally {
      setSigningOut(false)
    }
  }

  function privatePage(content: ReactNode) {
    if (checkingSession) return <CheckingSession />
    if (!user) return <AuthPage onSignIn={signIn} sessionMessage={sessionMessage} />
    return content
  }

  return (
    <>
      <header className="topbar">
        <Brand />
        {user && (
          <nav className="app-nav" aria-label="Основная навигация">
            <NavLink to="/">Поездки</NavLink>
            <NavLink to="/events">Мероприятия</NavLink>
          </nav>
        )}
        {user && (
          <div className="account">
            <span className="account-name">{user.displayName}</span>
            <button className="button secondary logout" type="button" disabled={signingOut}
              onClick={signOut}>{signingOut ? 'Выходим…' : 'Выйти'}</button>
          </div>
        )}
      </header>
      {user && sessionMessage && (
        <div className="page global-notice"><Notice>{sessionMessage}</Notice></div>
      )}
      <Routes>
        <Route path="/invitations/:token" element={
          <InvitationRoute user={user} checkingSession={checkingSession} onUnauthorized={sessionExpired} />
        } />
        <Route path="/invitations/:token/login" element={
          <InvitationLoginRoute user={user} checkingSession={checkingSession}
            onSignIn={signIn} sessionMessage={sessionMessage} />
        } />
        <Route path="/event-invitations/:token" element={
          <EventInvitationRoute user={user} checkingSession={checkingSession} onUnauthorized={sessionExpired} />
        } />
        <Route path="/event-invitations/:token/login" element={
          <InvitationLoginRoute user={user} checkingSession={checkingSession} getInvitationPath={eventInvitationPath}
            onSignIn={signIn} sessionMessage={sessionMessage} />
        } />
        <Route path="/events" element={privatePage(
          user && <EventList currentUserId={user.id} onUnauthorized={sessionExpired} />,
        )} />
        <Route path="/events/new" element={privatePage(<CreateEventPage onUnauthorized={sessionExpired} />)} />
        <Route path="/events/:eventId" element={privatePage(
          user && <EventDetailRoute currentUserId={user.id} onUnauthorized={sessionExpired} />,
        )} />
        <Route path="/" element={privatePage(<TripList onUnauthorized={sessionExpired} />)} />
        <Route path="/trips/new" element={privatePage(<CreateTripPage onUnauthorized={sessionExpired} />)} />
        <Route path="/trips/:tripId" element={
          user
            ? <TripDetailRoute currentUserId={user.id} onUnauthorized={sessionExpired} />
            : privatePage(null)
        } />
        <Route path="/trips/:tripId/ideas/:ideaId" element={
          user
            ? <IdeaRoute currentUserId={user.id} onUnauthorized={sessionExpired} />
            : privatePage(null)
        } />
        <Route path="*" element={privatePage(
          <main className="page narrow-page">
            <div className="panel">
              <h1>Страница не найдена</h1>
              <Link className="back-link" to="/">Вернуться к поездкам</Link>
            </div>
          </main>,
        )} />
      </Routes>
    </>
  )
}
