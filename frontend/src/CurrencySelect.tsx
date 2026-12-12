const supported = typeof Intl.supportedValuesOf === 'function' ? Intl.supportedValuesOf : undefined
const collator = new Intl.Collator('ru')
const currencyNames = new Intl.DisplayNames('ru', { type: 'currency', fallback: 'none' })

const commonCurrencies = ['RUB', 'USD', 'EUR', 'KZT', 'BYN', 'CNY', 'TRY', 'GBP', 'AED', 'THB']

function currencyLabel(code: string) {
  const name = currencyNames.of(code)
  return name ? name[0].toLocaleUpperCase('ru') + name.slice(1) + ' (' + code + ')' : code
}

const otherCurrencies = (supported?.('currency') ?? []).filter((code) => !commonCurrencies.includes(code))
  .sort((a, b) => collator.compare(currencyLabel(a), currencyLabel(b)))

export function CurrencySelect({ initialCurrency }: { initialCurrency?: string | null }) {
  const savedCurrency = initialCurrency
    && !commonCurrencies.includes(initialCurrency) && !otherCurrencies.includes(initialCurrency)
    ? initialCurrency : null

  return (
    <select name="currency" defaultValue={initialCurrency ?? ''}>
      <option value="">Не выбрана</option>
      {savedCurrency && <option value={savedCurrency}>{currencyLabel(savedCurrency)}</option>}
      <optgroup label="Часто используемые">
        {commonCurrencies.map((code) => <option key={code} value={code}>{currencyLabel(code)}</option>)}
      </optgroup>
      {otherCurrencies.length > 0 && (
        <optgroup label="Другие валюты">
          {otherCurrencies.map((code) => <option key={code} value={code}>{currencyLabel(code)}</option>)}
        </optgroup>
      )}
    </select>
  )
}
