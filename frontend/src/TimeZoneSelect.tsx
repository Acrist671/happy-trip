const russianTimeZones = [
  ['Europe/Kaliningrad', 'UTC+02:00', 'Калининград'],
  ['Europe/Moscow', 'UTC+03:00', 'Москва'],
  ['Europe/Samara', 'UTC+04:00', 'Самара'],
  ['Asia/Yekaterinburg', 'UTC+05:00', 'Екатеринбург'],
  ['Asia/Omsk', 'UTC+06:00', 'Омск'],
  ['Asia/Novosibirsk', 'UTC+07:00', 'Новосибирск'],
  ['Asia/Irkutsk', 'UTC+08:00', 'Иркутск'],
  ['Asia/Yakutsk', 'UTC+09:00', 'Якутск'],
  ['Asia/Vladivostok', 'UTC+10:00', 'Владивосток'],
  ['Asia/Magadan', 'UTC+11:00', 'Магадан'],
  ['Asia/Kamchatka', 'UTC+12:00', 'Петропавловск-Камчатский'],
]

const worldTimeZones = [
  // The Etc/GMT identifiers use the opposite sign from the UTC offset.
  ['Etc/GMT+12', 'UTC−12:00', 'Остров Бейкер, без постоянных жителей'],
  ['Pacific/Pago_Pago', 'UTC−11:00', 'Паго-Паго'],
  ['Pacific/Honolulu', 'UTC−10:00', 'Гонолулу'],
  ['Pacific/Marquesas', 'UTC−09:30', 'Тайохаэ'],
  ['Pacific/Gambier', 'UTC−09:00', 'Рикитеа'],
  ['Pacific/Pitcairn', 'UTC−08:00', 'Адамстаун'],
  ['America/Phoenix', 'UTC−07:00', 'Финикс'],
  ['America/Mexico_City', 'UTC−06:00', 'Мехико'],
  ['America/Bogota', 'UTC−05:00', 'Богота'],
  ['America/Caracas', 'UTC−04:00', 'Каракас'],
  ['America/St_Johns', 'UTC−03:30 / −02:30', 'Сент-Джонс'],
  ['America/Sao_Paulo', 'UTC−03:00', 'Сан-Паулу'],
  ['America/Noronha', 'UTC−02:00', 'Вила-дус-Ремедиус'],
  ['Atlantic/Cape_Verde', 'UTC−01:00', 'Прая'],
  ['UTC', 'UTC+00:00', 'Аккра'],
  ['Africa/Lagos', 'UTC+01:00', 'Лагос'],
  ['Asia/Tehran', 'UTC+03:30', 'Тегеран'],
  ['Asia/Kabul', 'UTC+04:30', 'Кабул'],
  ['Asia/Kolkata', 'UTC+05:30', 'Нью-Дели'],
  ['Asia/Kathmandu', 'UTC+05:45', 'Катманду'],
  ['Asia/Yangon', 'UTC+06:30', 'Янгон'],
  ['Australia/Eucla', 'UTC+08:45', 'Юкла'],
  ['Australia/Darwin', 'UTC+09:30', 'Дарвин'],
  ['Australia/Lord_Howe', 'UTC+10:30 / +11:00', 'Лорд-Хау'],
  ['Pacific/Chatham', 'UTC+12:45 / +13:45', 'Вайтанги, острова Чатем'],
  ['Pacific/Apia', 'UTC+13:00', 'Апиа'],
  ['Pacific/Kiritimati', 'UTC+14:00', 'Табвакеа, Киритимати'],
]

const listedTimeZones = new Set([...russianTimeZones, ...worldTimeZones].map(([zone]) => zone))
const deviceTimeZone = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'
export const defaultTimeZone = listedTimeZones.has(deviceTimeZone) ? deviceTimeZone : ''

export function TimeZoneSelect({ value, initialTimeZone, onChange }: {
  value: string
  initialTimeZone?: string
  onChange: (timeZone: string) => void
}) {
  const savedTimeZone = initialTimeZone && !listedTimeZones.has(initialTimeZone) ? initialTimeZone : null

  return (
    <select name="timeZone" value={value} required onChange={(event) => onChange(event.currentTarget.value)}>
      <option value="" disabled hidden>Выберите часовой пояс</option>
      {savedTimeZone && <option value={savedTimeZone}>{savedTimeZone} (сохранённый пояс)</option>}
      <optgroup label="Россия">
        {russianTimeZones.map(([zone, offset, city]) =>
          <option key={zone} value={zone}>{offset} — {city}</option>,
        )}
      </optgroup>
      <optgroup label="Остальные часовые пояса">
        {worldTimeZones.map(([zone, offset, city]) =>
          <option key={zone} value={zone}>{offset} — {city}</option>,
        )}
      </optgroup>
    </select>
  )
}
