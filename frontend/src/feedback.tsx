import type { ReactNode } from 'react'

export function Notice({ children }: { children: ReactNode }) {
  return <p className="notice" role="alert">{children}</p>
}

export function LoadError({ message, retry }: { message: string; retry: () => void }) {
  return (
    <div className="status-panel">
      <Notice>{message}</Notice>
      <button type="button" className="button secondary" onClick={retry}>Повторить</button>
    </div>
  )
}
