import type { AvailabilityDraft, AvailabilityFieldErrors } from '@/types/subcontractorAvailability'

const DATE = /^\d{4}-\d{2}-\d{2}$/
const TIME = /^\d{2}:\d{2}$/

function businessNow(now: Date, timeZone?: string) {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(now)
  const part = (type: Intl.DateTimeFormatPartTypes) => parts.find((item) => item.type === type)?.value
  return { today: `${part('year')}-${part('month')}-${part('day')}`, time: `${part('hour')}:${part('minute')}` }
}

export function validateAvailability(
  draft: AvailabilityDraft,
  now: Date,
  timeZone?: string,
): AvailabilityFieldErrors {
  const errors: AvailabilityFieldErrors = {}
  const { today, time } = businessNow(now, timeZone)
  const validDate = DATE.test(draft.date)
  const validStart = TIME.test(draft.startTime)

  if (!validDate) {
    errors.date = 'availability.date.required'
  } else if (draft.date < today) {
    errors.date = 'availability.date.past'
  }

  if (!validStart) {
    errors.startTime = 'availability.startTime.required'
  } else if (draft.date === today && draft.startTime <= time) {
    errors.startTime = 'availability.startTime.past'
  }

  if (!TIME.test(draft.endTime)) {
    errors.endTime = 'availability.endTime.required'
  } else if (validStart && draft.endTime <= draft.startTime) {
    errors.endTime = 'availability.endTime.beforeStart'
  }

  return errors
}
