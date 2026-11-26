import { useCallback, useState } from 'react'
import type { SubmitEvent } from 'react'
import { api, errorMessage, isUnauthorized } from './api'
import type { IdeaComment } from './api'
import { LoadError, Notice } from './feedback'
import { useResource } from './useResource'
import type { OnUnauthorized } from './useResource'

const commentLimit = 2000
const commentDate = new Intl.DateTimeFormat('ru-RU', {
  dateStyle: 'medium',
  timeStyle: 'short',
})

type IdeaCommentsProps = {
  tripId: string
  ideaId: string
  currentUserId: string
  onUnauthorized: OnUnauthorized
}

export function IdeaComments(props: IdeaCommentsProps) {
  const { tripId, ideaId, onUnauthorized } = props
  const load = useCallback((signal: AbortSignal) =>
    api.ideaComments(tripId, ideaId, signal), [tripId, ideaId])
  const { state, retry } = useResource(load, onUnauthorized)

  return (
    <section className="panel comments-panel" aria-labelledby="comments-heading">
      <div className="section-heading">
        <h2 id="comments-heading">Комментарии</h2>
      </div>
      {state.status === 'loading' && <p className="loading" role="status">Загружаем комментарии…</p>}
      {state.status === 'error' && <LoadError message={state.message} retry={retry} />}
      {state.status === 'ready' && <CommentThread initial={state.value} {...props} />}
    </section>
  )
}

function CommentThread({ initial, tripId, ideaId, currentUserId, onUnauthorized }: IdeaCommentsProps & {
  initial: IdeaComment[]
}) {
  const [comments, setComments] = useState(initial)
  const [text, setText] = useState('')
  const [deleteId, setDeleteId] = useState<string | null>(null)
  const [pending, setPending] = useState<'create' | 'delete' | null>(null)
  const [error, setError] = useState<{ action: 'create' | 'delete'; message: string } | null>(null)

  async function perform(action: NonNullable<typeof pending>, operation: () => Promise<void>) {
    if (pending) return
    setPending(action)
    setError(null)
    try {
      await operation()
    } catch (failure) {
      if (isUnauthorized(failure)) onUnauthorized()
      else setError({ action, message: errorMessage(failure) })
    } finally {
      setPending(null)
    }
  }

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    const trimmed = text.trim()
    if (!trimmed) {
      setError({ action: 'create', message: 'Комментарий не может быть пустым.' })
      return
    }
    await perform('create', async () => {
      const created = await api.createIdeaComment(tripId, ideaId, trimmed)
      setComments((current) => [...current, created])
      setText('')
    })
  }

  function confirmDeletion(commentId: string | null) {
    setError(null)
    setDeleteId(commentId)
  }

  async function remove(commentId: string) {
    await perform('delete', async () => {
      await api.deleteIdeaComment(tripId, ideaId, commentId)
      setComments((current) => current.filter((comment) => comment.id !== commentId))
      setDeleteId(null)
    })
  }

  return (
    <>
      {comments.length ? (
        <ul className="comments-list">
          {comments.map((comment) => (
            <li className="comment" key={comment.id}>
              <div className="comment-meta">
                <strong>{comment.authorDisplayName}</strong>
                <time dateTime={comment.createdAt}>{commentDate.format(new Date(comment.createdAt))}</time>
              </div>
              <p className="comment-text">{comment.text}</p>
              {comment.authorId === currentUserId && (
                deleteId === comment.id ? (
                  <div className="idea-confirm">
                    <p>Удалить этот комментарий?</p>
                    {error?.action === 'delete' && <Notice>{error.message}</Notice>}
                    <div className="form-actions">
                      <button className="button danger" type="button" disabled={pending !== null}
                        onClick={() => void remove(comment.id)}>
                        {pending === 'delete' ? 'Удаляем…' : 'Да, удалить'}
                      </button>
                      <button className="button secondary" type="button" disabled={pending !== null}
                        onClick={() => confirmDeletion(null)}>Отмена</button>
                    </div>
                  </div>
                ) : (
                  <button className="text-button comment-remove" type="button" disabled={pending !== null}
                    onClick={() => confirmDeletion(comment.id)}>Удалить комментарий</button>
                )
              )}
            </li>
          ))}
        </ul>
      ) : <p className="muted comments-empty">Комментариев пока нет.</p>}
      <form className="comment-form" onSubmit={submit}>
        {error?.action === 'create' && <Notice>{error.message}</Notice>}
        <fieldset className="form-fields" disabled={pending !== null}>
          <label>
            Новый комментарий
            <textarea required maxLength={commentLimit} rows={3} value={text}
              onChange={(event) => setText(event.target.value)} />
          </label>
          <div className="form-actions">
            <button className="button primary" type="submit">
              {pending === 'create' ? 'Отправляем…' : 'Отправить'}
            </button>
          </div>
        </fieldset>
      </form>
    </>
  )
}
