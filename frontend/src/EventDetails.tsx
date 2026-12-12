import type { EventInformation, EventStatus } from './api'
import { createScheduleClock, formatScheduleDay } from './scheduleTime'

export const eventStatusLabels: Record<EventStatus, string> = {
  UPCOMING: 'Предстоит',
  STARTED: 'Идёт',
  COMPLETED: 'Завершено',
  CANCELLED: 'Отменено',
}

export function eventPath(eventId: string) {
  return '/events/' + encodeURIComponent(eventId)
}

export function formatEventTime(instant: string, timeZone: string) {
  let clock
  let suffix = ''
  try {
    clock = createScheduleClock(timeZone)
  } catch {
    clock = createScheduleClock('UTC')
    suffix = ' UTC'
  }
  return formatScheduleDay(clock.day(instant)) + ' в ' + clock.time(instant) + suffix
}

function venueLink(value: string | null) {
  if (!value) return null
  try {
    const url = new URL(value)
    return url.protocol === 'https:' || url.protocol === 'http:' ? url.href : null
  } catch {
    return null
  }
}

export function EventFacts({ venue, startsAt, timeZone, description, url, estimatedCost, currency }: EventInformation) {
  const link = venueLink(url)
  const cost = estimatedCost !== null && currency
    ? new Intl.NumberFormat('ru-RU', { style: 'currency', currency }).format(estimatedCost)
    : null
  return (
    <>
      <dl>
        <div><dt>Когда</dt><dd><time dateTime={startsAt}>{formatEventTime(startsAt, timeZone)}</time></dd></div>
        <div><dt>Часовой пояс</dt><dd>{timeZone}</dd></div>
        <div><dt>Где</dt><dd>{venue}</dd></div>
        {cost !== null && <div><dt>Стоимость на человека</dt><dd>{cost}</dd></div>}
      </dl>
      {description && <p className="event-description">{description}</p>}
      {link && <a className="event-venue-link back-link" href={link} target="_blank" rel="noreferrer">Сайт площадки</a>}
    </>
  )
}
