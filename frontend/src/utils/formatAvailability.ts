const DAY_FORMAT: Intl.DateTimeFormatOptions = {
  weekday: 'long',
  year: 'numeric',
  month: 'long',
  day: 'numeric',
}

export function formatAvailabilityDay(instant: string, locale: string, timeZone?: string) {
  return new Intl.DateTimeFormat(locale, { ...DAY_FORMAT, timeZone }).format(new Date(instant))
}
