import { useCallback, useState } from 'react'
import type { SubmitEvent } from 'react'
import { useNavigate } from 'react-router'
import { ApiError, api, errorMessage, isUnauthorized } from './api'
import { LoadError, Notice } from './feedback'
import { useResource } from './useResource'
import type { OnUnauthorized } from './useResource'

type TripMembersProps = {
  tripId: string
  currentUserId: string
  onUnauthorized: OnUnauthorized
  onOrganizerChange: (isOrganizer: boolean) => void
}

type MemberAction = 'transfer' | 'leave' | 'delete'

export function TripMembers({ tripId, currentUserId, onUnauthorized, onOrganizerChange }: TripMembersProps) {
  const navigate = useNavigate()
  const [action, setAction] = useState<MemberAction | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const load = useCallback(async (signal: AbortSignal) => {
    const members = await api.tripMembers(tripId, signal)
    if (!signal.aborted) {
      onOrganizerChange(members.some((member) => member.userId === currentUserId && member.role === 'ORGANIZER'))
    }
    return members.sort((a, b) => {
      if (a.role !== b.role) return a.role === 'ORGANIZER' ? -1 : 1
      return a.displayName.localeCompare(b.displayName, 'ru')
    })
  }, [tripId, currentUserId, onOrganizerChange])
  const { state, retry } = useResource(load, onUnauthorized)
  const members = state.status === 'ready' ? state.value : []
  const membership = members.find((member) => member.userId === currentUserId)
  const isOrganizer = membership?.role === 'ORGANIZER'
  const canDeleteTrip = isOrganizer && members.length === 1
  const candidates = members.filter((member) => member.userId !== currentUserId && member.role === 'PARTICIPANT')

  function openAction(next: MemberAction | null) {
    setError('')
    setMessage('')
    setAction(next)
  }

  function requestLeave() {
    if (!isOrganizer) {
      openAction('leave')
      return
    }
    setMessage('')
    setError(canDeleteTrip
      ? 'Вы единственный участник. Чтобы убрать поездку, нажмите «Удалить поездку».'
      : 'Перед выходом передайте роль организатора другому участнику.')
  }

  async function perform(operation: () => Promise<void>) {
    if (busy) return
    setBusy(true)
    setError('')
    try {
      await operation()
    } catch (failure) {
      if (isUnauthorized(failure)) {
        onUnauthorized()
      } else {
        setError(errorMessage(failure))
        if (failure instanceof ApiError && [403, 404, 409].includes(failure.status)) {
          setAction(null)
          retry()
        }
      }
    } finally {
      setBusy(false)
    }
  }

  async function transfer(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    const userId = new FormData(event.currentTarget).get('userId')
    if (typeof userId !== 'string' || !candidates.some((candidate) => candidate.userId === userId)) return

    await perform(async () => {
      await api.transferTripOrganizer(tripId, userId)
      onOrganizerChange(false)
      setAction(null)
      setMessage('Роль организатора передана. Вы остались участником поездки.')
      retry()
    })
  }

  async function leave() {
    await perform(async () => {
      await api.leaveTrip(tripId)
      navigate('/', { replace: true, state: { tripNotice: 'Вы покинули поездку.' } })
    })
  }

  async function deleteTrip() {
    if (!canDeleteTrip) return
    await perform(async () => {
      await api.deleteTrip(tripId)
      navigate('/', { replace: true, state: { tripNotice: 'Поездка удалена.' } })
    })
  }

  return (
    <section className="panel members-panel" aria-labelledby="members-heading">
      <div className="section-heading">
        <h2 id="members-heading">Участники</h2>
      </div>
      {message && <p className="members-message" role="status">{message}</p>}
      {state.status === 'loading' && <p className="loading" role="status">Загружаем участников…</p>}
      {state.status === 'error' && <LoadError message={state.message} retry={retry} />}
      {state.status === 'ready' && (
        members.length ? (
          <ul className="members-list">
            {members.map((member) => (
              <li key={member.userId}>
                <span className="member-name">
                  {member.displayName}{member.userId === currentUserId && <span className="muted"> (вы)</span>}
                </span>
                <span className="role">{member.role === 'ORGANIZER' ? 'Организатор' : 'Участник'}</span>
              </li>
            ))}
          </ul>
        ) : <p className="muted members-empty">В поездке пока нет участников.</p>
      )}
      {(membership || error) && (
        <div className="member-actions">
          {error && <Notice>{error}</Notice>}
          {membership && action === null && (
            <div className="form-actions">
              {isOrganizer && candidates.length > 0 && (
                <button type="button" className="button secondary" disabled={busy}
                  onClick={() => openAction('transfer')}>Передать роль организатора</button>
              )}
              <button type="button" className="button danger-secondary" disabled={busy}
                onClick={requestLeave}>Покинуть поездку</button>
              {canDeleteTrip && (
                <button type="button" className="button danger-secondary" disabled={busy}
                  onClick={() => openAction('delete')}>Удалить поездку</button>
              )}
            </div>
          )}
          {isOrganizer && action === 'transfer' && (
            <form onSubmit={transfer}>
              <fieldset className="form-fields" disabled={busy}>
                <label>
                  Новый организатор
                  <select name="userId" required defaultValue="">
                    <option value="" disabled>Выберите участника</option>
                    {candidates.map((candidate) => (
                      <option key={candidate.userId} value={candidate.userId}>{candidate.displayName}</option>
                    ))}
                  </select>
                </label>
                <p className="muted">После передачи роли вы останетесь участником поездки.</p>
                <div className="form-actions">
                  <button type="submit" className="button primary">{busy ? 'Передаём…' : 'Подтвердить передачу'}</button>
                  <button type="button" className="button secondary" onClick={() => openAction(null)}>Отмена</button>
                </div>
              </fieldset>
            </form>
          )}
          {membership && !isOrganizer && action === 'leave' && (
            <div>
              <p>После выхода поездка исчезнет из списка «Мои поездки».</p>
              <div className="form-actions">
                <button type="button" className="button danger" disabled={busy} onClick={() => void leave()}>
                  {busy ? 'Выходим…' : 'Подтвердить выход'}
                </button>
                <button type="button" className="button secondary" disabled={busy}
                  onClick={() => openAction(null)}>Отмена</button>
              </div>
            </div>
          )}
          {canDeleteTrip && action === 'delete' && (
            <div>
              <p>Поездка и все её данные будут удалены без возможности восстановления.</p>
              <div className="form-actions">
                <button type="button" className="button danger" disabled={busy} onClick={() => void deleteTrip()}>
                  {busy ? 'Удаляем…' : 'Подтвердить удаление'}
                </button>
                <button type="button" className="button secondary" disabled={busy}
                  onClick={() => openAction(null)}>Отмена</button>
              </div>
            </div>
          )}
        </div>
      )}
    </section>
  )
}
