const dayMs = 24 * 60 * 60 * 1000

const dayLabel = new Intl.DateTimeFormat('ru-RU', {
  weekday: 'long',
  day: 'numeric',
  month: 'long',
  year: 'numeric',
  timeZone: 'UTC',
})

export function formatScheduleDay(day: string) {
  return dayLabel.format(new Date(day + 'T00:00:00Z'))
}

export type ScheduleTimeInput = {
  instant: string
  value: string
  occurrence: number
}

export function createScheduleClock(zone: string) {
  // Java ZoneId also accepts offsets and UTC/GMT/UT-prefixed offsets.
  const offset = /^(?:UTC|GMT|UT)?([+-])(\d{1,2})(?::?(\d{2}))?(?::?(\d{2}))?$/.exec(zone)
  const fixedOffset = offset
    ? (offset[1] === '-' ? -1 : 1) *
      (Number(offset[2]) * 3600 + Number(offset[3] ?? 0) * 60 + Number(offset[4] ?? 0)) * 1000
    : null
  const intlZone = ['Z', 'UT', 'GMT0'].includes(zone) ? 'UTC' : zone
  const partsFormatter = fixedOffset === null ? new Intl.DateTimeFormat('en-CA', {
    timeZone: intlZone,
    calendar: 'iso8601',
    numberingSystem: 'latn',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hourCycle: 'h23',
  }) : null

  function wallTime(instant: number) {
    if (!partsFormatter) return new Date(instant + (fixedOffset ?? 0)).toISOString().slice(0, 19)
    const parts = Object.fromEntries(partsFormatter.formatToParts(instant).map(({ type, value }) => [type, value]))
    return `${parts.year.padStart(4, '0')}-${parts.month}-${parts.day}T${parts.hour}:${parts.minute}:${parts.second}`
  }

  function toInstants(value: string) {
    if (!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(value)) return []
    const local = value + ':00'
    const utc = Date.parse(local + 'Z')
    if (!Number.isFinite(utc)) return []

    // Sample offsets on both sides of a clock change, then verify each local time.
    const offsets = new Set([utc - dayMs, utc, utc + dayMs].map((point) =>
      Date.parse(wallTime(point) + 'Z') - point,
    ))
    return [...offsets]
      .map((offsetMs) => utc - offsetMs)
      .filter((candidate) => wallTime(candidate) === local)
      .sort((a, b) => a - b)
      .map((candidate) => new Date(candidate).toISOString())
  }

  function toInput(instant: string): ScheduleTimeInput {
    const timestamp = Date.parse(instant)
    const value = wallTime(timestamp).slice(0, 16)
    // The input shows minutes, but an unchanged value keeps the original instant.
    const occurrence = toInstants(value).findIndex((candidate) => {
      const elapsed = timestamp - Date.parse(candidate)
      return elapsed >= 0 && elapsed < 60_000
    })
    return { instant, value, occurrence: Math.max(0, occurrence) }
  }

  return {
    toInstants,
    toInput,
    day: (iso: string) => wallTime(Date.parse(iso)).slice(0, 10),
    time: (iso: string) => wallTime(Date.parse(iso)).slice(11, 16),
  }
}

export type ScheduleClock = ReturnType<typeof createScheduleClock>
