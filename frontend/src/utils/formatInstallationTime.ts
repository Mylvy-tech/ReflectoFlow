export function installationWindow(startsAt: string, endsAt: string, locale: string, timeZone?: string) {
  const start = new Date(startsAt)
  const end = new Date(endsAt)
  // A quote can specify hundredths of an hour, down to 36 seconds.
  const timeStyle = start.getUTCSeconds() || end.getUTCSeconds() ? 'medium' : 'short'
  const time = new Intl.DateTimeFormat(locale, { timeZone, timeStyle })
  return time.format(start) + ' – ' + time.format(end)
}

export function installationDuration(hours: number, locale: string) {
  return new Intl.NumberFormat(locale, {
    style: 'unit', unit: 'hour', unitDisplay: 'long',
  }).format(hours)
}
