const russianCities = new Map([
  ['Europe/Kaliningrad', 'Калининград'],
  ['Europe/Moscow', 'Москва, Санкт-Петербург, Казань'],
  ['Europe/Kirov', 'Киров'],
  ['Europe/Volgograd', 'Волгоград'],
  ['Europe/Astrakhan', 'Астрахань'],
  ['Europe/Saratov', 'Саратов'],
  ['Europe/Ulyanovsk', 'Ульяновск'],
  ['Europe/Samara', 'Самара, Ижевск'],
  ['Asia/Yekaterinburg', 'Екатеринбург, Уфа, Пермь'],
  ['Asia/Omsk', 'Омск'],
  ['Asia/Novosibirsk', 'Новосибирск'],
  ['Asia/Barnaul', 'Барнаул'],
  ['Asia/Tomsk', 'Томск'],
  ['Asia/Novokuznetsk', 'Новокузнецк, Кемерово'],
  ['Asia/Krasnoyarsk', 'Красноярск'],
  ['Asia/Irkutsk', 'Иркутск, Улан-Удэ'],
  ['Asia/Chita', 'Чита'],
  ['Asia/Yakutsk', 'Якутск'],
  ['Asia/Khandyga', 'Хандыга'],
  ['Asia/Vladivostok', 'Владивосток, Хабаровск'],
  ['Asia/Ust-Nera', 'Усть-Нера'],
  ['Asia/Magadan', 'Магадан'],
  ['Asia/Sakhalin', 'Южно-Сахалинск'],
  ['Asia/Srednekolymsk', 'Среднеколымск'],
  ['Asia/Kamchatka', 'Петропавловск-Камчатский'],
  ['Asia/Anadyr', 'Анадырь'],
])

const otherCities = new Map([
  ['Europe/Minsk', 'Минск'],
  ['Europe/Kiev', 'Киев'],
  ['Europe/Kyiv', 'Киев'],
  ['Asia/Almaty', 'Алматы, Астана'],
  ['Asia/Bishkek', 'Бишкек'],
  ['Asia/Tashkent', 'Ташкент'],
  ['Asia/Tbilisi', 'Тбилиси'],
  ['Asia/Yerevan', 'Ереван'],
  ['Asia/Baku', 'Баку'],
  ['Asia/Dubai', 'Дубай'],
  ['Asia/Bangkok', 'Бангкок'],
  ['Asia/Tokyo', 'Токио'],
  ['Europe/Istanbul', 'Стамбул'],
  ['Europe/Paris', 'Париж'],
  ['Europe/Berlin', 'Берлин'],
  ['Europe/London', 'Лондон'],
  ['America/New_York', 'Нью-Йорк'],
])

const supported = typeof Intl.supportedValuesOf === 'function' ? Intl.supportedValuesOf : undefined
const collator = new Intl.Collator('ru')
const currencyNames = new Intl.DisplayNames('ru', { type: 'currency', fallback: 'none' })

export function timeZoneLabel(zone: string) {
  return russianCities.get(zone) ?? otherCities.get(zone) ?? (zone.split('/').at(-1) ?? zone).replaceAll('_', ' ')
}

export const russianTimeZones = [...russianCities.keys()]
  .sort((a, b) => collator.compare(timeZoneLabel(a), timeZoneLabel(b)))

const availableTimeZones = supported?.('timeZone') ?? [...otherCities.keys()].filter((zone) => zone !== 'Europe/Kiev')
export const worldTimeZones = availableTimeZones.filter((zone) => zone !== 'UTC' && !russianCities.has(zone))
  .sort((a, b) => collator.compare(timeZoneLabel(a), timeZoneLabel(b)))

export const commonCurrencies = ['RUB', 'USD', 'EUR', 'KZT', 'BYN', 'CNY', 'TRY', 'GBP', 'AED', 'THB']

export function currencyLabel(code: string) {
  const name = currencyNames.of(code)
  return name ? name[0].toLocaleUpperCase('ru') + name.slice(1) + ' (' + code + ')' : code
}

export const otherCurrencies = (supported?.('currency') ?? []).filter((code) => !commonCurrencies.includes(code))
  .sort((a, b) => collator.compare(currencyLabel(a), currencyLabel(b)))
