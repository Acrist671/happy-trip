import { useCallback, useState } from 'react'
import type { SubmitEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ApiError, api, errorMessage, isUnauthorized } from './api'
import type { Idea, IdeaFields } from './api'
import { IdeaComments } from './IdeaComments'
import { LoadError, Notice } from './feedback'
import { useResource } from './useResource'
import type { OnUnauthorized } from './useResource'

function tripPath(tripId: string) {
  return '/trips/' + encodeURIComponent(tripId)
}

export function ideaPath(tripId: string, ideaId: string) {
  return tripPath(tripId) + '/ideas/' + encodeURIComponent(ideaId)
}

function safeIdeaUrl(value: string | null) {
  if (!value) return null

  try {
    const url = new URL(value)
    return url.protocol === 'https:' || url.protocol === 'http:' ? url.href : null
  } catch {
    return null
  }
}

const votePlural = new Intl.PluralRules('ru-RU')

function formatVotes(count: number) {
  const form = votePlural.select(count)
  const unit = form === 'one' ? 'голос' : form === 'few' ? 'голоса' : 'голосов'
  return count.toLocaleString('ru-RU') + ' ' + unit
}

function formatCost({ estimatedCost, currency }: IdeaFields) {
  if (estimatedCost === null || currency === null) return null
  return new Intl.NumberFormat('ru-RU', { style: 'currency', currency }).format(estimatedCost)
}

function IdeaEditor({ initial, submitLabel, busy, onSubmit, onCancel }: {
  initial?: IdeaFields
  submitLabel: string
  busy: boolean
  onSubmit: (fields: IdeaFields) => Promise<void>
  onCancel: () => void
}) {
  const [validationError, setValidationError] = useState('')

  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy) return
    const form = new FormData(event.currentTarget)
    const text = (name: string) => String(form.get(name) ?? '').trim()
    const title = text('title')
    const description = text('description')
    const cost = text('estimatedCost')
    const currency = text('currency').toUpperCase()
    const url = text('url')

    if (!title || !description) {
      setValidationError('Укажите название и описание идеи.')
      return
    }
    if (Boolean(cost) !== Boolean(currency)) {
      setValidationError('Укажите стоимость и валюту вместе или оставьте оба поля пустыми.')
      return
    }
    if (url && !safeIdeaUrl(url)) {
      setValidationError('Укажите ссылку, которая начинается с http:// или https://.')
      return
    }

    setValidationError('')
    void onSubmit({
      title,
      description,
      estimatedCost: cost === '' ? null : Number(cost),
      currency: currency || null,
      url: url || null,
    })
  }

  return (
    <form className="idea-form" onSubmit={submit}>
      {validationError && <Notice>{validationError}</Notice>}
      <fieldset className="form-fields" disabled={busy}>
        <label>
          Название идеи
          <input name="title" required maxLength={60}
            defaultValue={initial?.title ?? ''} placeholder="Например, прогулка по старому городу" />
        </label>
        <label>
          Описание
          <textarea name="description" required maxLength={2000} rows={4}
            defaultValue={initial?.description ?? ''} />
        </label>
        <div className="idea-cost-row">
          <label>
            Стоимость
            <input name="estimatedCost" type="number" min="0" max="99999999.99" step=".01"
              defaultValue={initial?.estimatedCost ?? ''} placeholder="Необязательно" />
          </label>
          <label>
            Валюта
            <input name="currency" pattern="[A-Za-z]{3}" maxLength={3}
              defaultValue={initial?.currency ?? ''} placeholder="RUB" />
          </label>
        </div>
        <label>
          Ссылка
          <input name="url" type="url" maxLength={2048}
            defaultValue={initial?.url ?? ''} placeholder="https://…" />
        </label>
        <div className="form-actions">
          <button className="button primary" type="submit">{busy ? 'Сохраняем…' : submitLabel}</button>
          <button className="button secondary" type="button" onClick={onCancel}>Отмена</button>
        </div>
      </fieldset>
    </form>
  )
}

function IdeaCard({ idea, tripId }: { idea: Idea; tripId: string }) {
  const cost = formatCost(idea)
  return (
    <Link className="idea-card" to={ideaPath(tripId, idea.id)}>
      <div className="idea-card-heading">
        <h3>{idea.title}</h3>
        {idea.scheduled && <span className="role">В расписании</span>}
      </div>
      <p className="idea-excerpt">{idea.description}</p>
      <div className="idea-meta">
        <span>{idea.authorDisplayName}</span>
        {cost && <span>{cost}</span>}
        <strong>{formatVotes(idea.voteCount)}</strong>
      </div>
    </Link>
  )
}

export function TripIdeas({ tripId, onUnauthorized }: { tripId: string; onUnauthorized: OnUnauthorized }) {
  const load = useCallback((signal: AbortSignal) => api.ideas(tripId, signal), [tripId])
  const { state, retry } = useResource(load, onUnauthorized)
  const navigate = useNavigate()
  const [composing, setComposing] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function create(fields: IdeaFields) {
    setBusy(true)
    setError('')

    try {
      const ideaId = await api.createIdea(tripId, fields)
      if (ideaId) navigate(ideaPath(tripId, ideaId))
      else {
        setComposing(false)
        retry()
      }
    } catch (failure) {
      if (isUnauthorized(failure)) onUnauthorized()
      else setError(errorMessage(failure))
    } finally {
      setBusy(false)
    }
  }

  function cancel() {
    setComposing(false)
    setError('')
  }

  return (
    <section className="panel ideas-panel" aria-labelledby="ideas-heading">
      <div className="section-heading">
        <h2 id="ideas-heading">Идеи</h2>
        {!composing && (
          <button type="button" className="button secondary" onClick={() => setComposing(true)}>
            Предложить идею
          </button>
        )}
      </div>
      {composing && (
        <div className="idea-compose">
          <h3>Новая идея</h3>
          {error && <Notice>{error}</Notice>}
          <IdeaEditor busy={busy} onSubmit={create} onCancel={cancel} submitLabel="Добавить идею" />
        </div>
      )}
      {state.status === 'loading' && <p className="loading" role="status">Загружаем идеи…</p>}
      {state.status === 'error' && <LoadError message={state.message} retry={retry} />}
      {state.status === 'ready' && (
        state.value.length ? (
          <ul className="ideas-list">
            {state.value.map((idea) => (
              <li key={idea.id}><IdeaCard idea={idea} tripId={tripId} /></li>
            ))}
          </ul>
        ) : <p className="muted ideas-empty">Пока нет идей для этой поездки.</p>
      )}
    </section>
  )
}

type IdeaRouteProps = { currentUserId: string; onUnauthorized: OnUnauthorized }

export function IdeaRoute(props: IdeaRouteProps) {
  const { tripId, ideaId } = useParams<{ tripId: string; ideaId: string }>()
  if (!tripId || !ideaId) return null
  return <IdeaPage key={tripId + ':' + ideaId} tripId={tripId} ideaId={ideaId} {...props} />
}

function IdeaPage({ tripId, ideaId, currentUserId, onUnauthorized }: IdeaRouteProps & {
  tripId: string
  ideaId: string
}) {
  const load = useCallback((signal: AbortSignal) => api.idea(tripId, ideaId, signal), [tripId, ideaId])
  const { state, retry } = useResource(load, onUnauthorized)

  return (
    <main className="page narrow-page">
      <Link className="back-link" to={tripPath(tripId)}>К поездке</Link>
      {state.status === 'loading' && <p className="loading" role="status">Загружаем идею…</p>}
      {state.status === 'error' && <LoadError message={state.message} retry={retry} />}
      {state.status === 'ready' && (
        <>
          <IdeaDetail initial={state.value} tripId={tripId}
            currentUserId={currentUserId} onUnauthorized={onUnauthorized} />
          <IdeaComments tripId={tripId} ideaId={ideaId}
            currentUserId={currentUserId} onUnauthorized={onUnauthorized} />
        </>
      )}
    </main>
  )
}

function IdeaDetail({ initial, tripId, currentUserId, onUnauthorized }: IdeaRouteProps & {
  initial: Idea
  tripId: string
}) {
  const navigate = useNavigate()
  const [idea, setIdea] = useState(initial)
  const [mode, setMode] = useState<'view' | 'edit' | 'delete'>('view')
  const [pending, setPending] = useState<'vote' | 'edit' | 'delete' | null>(null)
  const [error, setError] = useState('')
  const canEdit = currentUserId === idea.authorId && !idea.scheduled
  const cost = formatCost(idea)
  const url = safeIdeaUrl(idea.url)

  function changeMode(next: typeof mode) {
    setError('')
    setMode(next)
  }

  async function perform(action: NonNullable<typeof pending>, operation: () => Promise<void>) {
    if (pending) return
    setPending(action)
    setError('')

    try {
      await operation()
    } catch (failure) {
      if (isUnauthorized(failure)) {
        onUnauthorized()
      } else {
        setError(errorMessage(failure))
        if (failure instanceof ApiError && failure.status === 409) {
          try {
            const updated = await api.idea(tripId, idea.id)
            setIdea(updated)
            if (updated.scheduled) setMode('view')
          } catch (refreshFailure) {
            if (isUnauthorized(refreshFailure)) onUnauthorized()
          }
        }
      }
    } finally {
      setPending(null)
    }
  }

  async function toggleVote() {
    await perform('vote', async () => {
      await api.setIdeaVote(tripId, idea.id, !idea.votedByMe)
      setIdea(await api.idea(tripId, idea.id))
    })
  }

  async function save(fields: IdeaFields) {
    await perform('edit', async () => {
      setIdea(await api.updateIdea(tripId, idea.id, fields))
      setMode('view')
    })
  }

  async function remove() {
    await perform('delete', async () => {
      await api.deleteIdea(tripId, idea.id)
      navigate(tripPath(tripId), { replace: true })
    })
  }

  return (
    <section className="panel idea-detail" aria-labelledby="idea-heading">
      <p className="detail-city">Идея для поездки</p>
      <h1 id="idea-heading">{idea.title}</h1>
      <div className="idea-meta">
        <span>{idea.authorDisplayName}</span>
        {cost && <span>{cost}</span>}
        <strong>{formatVotes(idea.voteCount)}</strong>
        {idea.scheduled && <span className="role">В расписании</span>}
      </div>
      {error && <Notice>{error}</Notice>}
      {mode === 'edit' && canEdit ? (
        <IdeaEditor initial={idea} busy={pending === 'edit'} onSubmit={save}
          onCancel={() => changeMode('view')} submitLabel="Сохранить" />
      ) : (
        <>
          <p className="idea-description">{idea.description}</p>
          {url && <a className="idea-external" href={url} target="_blank" rel="noopener noreferrer">
            Открыть ссылку
          </a>}
          {idea.scheduled ? (
            <p className="muted idea-closed">Голосование закрыто: идея уже в расписании.</p>
          ) : (
            <div className="form-actions">
              <button className="button primary" type="button" aria-pressed={idea.votedByMe}
                disabled={pending !== null || mode === 'delete'} onClick={toggleVote}>
                {pending === 'vote' ? 'Сохраняем…' : idea.votedByMe ? 'Снять голос' : 'Проголосовать'}
              </button>
              {canEdit && mode === 'view' && (
                <>
                  <button className="button secondary" type="button" disabled={pending !== null}
                    onClick={() => changeMode('edit')}>Редактировать</button>
                  <button className="button danger-secondary" type="button" disabled={pending !== null}
                    onClick={() => changeMode('delete')}>Удалить идею</button>
                </>
              )}
            </div>
          )}
          {mode === 'delete' && canEdit && (
            <div className="idea-confirm">
              <p>Удалить идею и её голоса и комментарии?</p>
              <div className="form-actions">
                <button className="button danger" type="button" disabled={pending !== null} onClick={remove}>
                  {pending === 'delete' ? 'Удаляем…' : 'Да, удалить'}
                </button>
                <button className="button secondary" type="button" disabled={pending !== null}
                  onClick={() => changeMode('view')}>Отмена</button>
              </div>
            </div>
          )}
        </>
      )}
    </section>
  )
}
