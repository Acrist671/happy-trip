import { useCallback, useEffect, useState } from 'react'
import { errorMessage, isUnauthorized } from './api'

export type OnUnauthorized = () => void

type Resource<T> =
  | { status: 'loading' }
  | { status: 'ready'; value: T }
  | { status: 'error'; message: string }

export function useResource<T>(
  load: (signal: AbortSignal) => Promise<T>,
  onUnauthorized?: OnUnauthorized,
) {
  const [state, setState] = useState<Resource<T>>({ status: 'loading' })
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setState({ status: 'loading' })

    load(controller.signal).then((value) => {
      if (!controller.signal.aborted) setState({ status: 'ready', value })
    }).catch((error: unknown) => {
      if (controller.signal.aborted) return
      if (onUnauthorized && isUnauthorized(error)) onUnauthorized()
      else setState({ status: 'error', message: errorMessage(error) })
    })

    return () => controller.abort()
  }, [load, onUnauthorized, attempt])

  const retry = useCallback(() => setAttempt((value) => value + 1), [])
  return { state, retry }
}
