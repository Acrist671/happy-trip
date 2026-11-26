import type { TripFields } from './api'

const tripDate = new Intl.DateTimeFormat('ru-RU', {
  day: 'numeric',
  month: 'long',
  year: 'numeric',
  timeZone: 'UTC',
})

export function formatDates({ startDate, endDate }: Pick<TripFields, 'startDate' | 'endDate'>) {
  const start = new Date(startDate + 'T12:00:00Z')
  const end = new Date(endDate + 'T12:00:00Z')
  return tripDate.formatRange(start, end)
}
