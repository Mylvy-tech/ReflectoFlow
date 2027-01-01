import { describe, expect, it } from 'vitest'
import { validateAvailability } from '../validateAvailability'

const zone = 'America/Toronto'
const now = new Date('2026-12-08T14:00:00Z')

describe('validateAvailability', () => {
  it('accepts a slot later today or on a later day', () => {
    expect(validateAvailability({ date: '2026-12-08', startTime: '10:00', endTime: '12:00' }, now, zone)).toEqual({})
    expect(validateAvailability({ date: '2026-12-09', startTime: '07:00', endTime: '08:00' }, now, zone)).toEqual({})
  })

  it('asks for every field when they are empty', () => {
    expect(validateAvailability({ date: '', startTime: '', endTime: '' }, now, zone)).toEqual({
      date: 'availability.date.required',
      startTime: 'availability.startTime.required',
      endTime: 'availability.endTime.required',
    })
  })

  it('refuses an end time that is not after the start time', () => {
    const endsFirst = { date: '2026-12-09', startTime: '12:00', endTime: '10:00' }
    const sameTime = { date: '2026-12-09', startTime: '10:00', endTime: '10:00' }
    expect(validateAvailability(endsFirst, now, zone)).toEqual({ endTime: 'availability.endTime.beforeStart' })
    expect(validateAvailability(sameTime, now, zone)).toEqual({ endTime: 'availability.endTime.beforeStart' })
  })

  it('refuses a past date, and a start time today that has already passed', () => {
    const yesterday = { date: '2026-12-07', startTime: '10:00', endTime: '12:00' }
    const startedToday = { date: '2026-12-08', startTime: '09:00', endTime: '12:00' }
    expect(validateAvailability(yesterday, now, zone)).toEqual({ date: 'availability.date.past' })
    expect(validateAvailability(startedToday, now, zone)).toEqual({ startTime: 'availability.startTime.past' })
  })

  it('uses the day and time of the business time zone, not of the browser', () => {
    const lateEvening = new Date('2026-12-09T03:00:00Z')
    const tonight = { date: '2026-12-08', startTime: '23:00', endTime: '23:30' }
    const earlierTonight = { date: '2026-12-08', startTime: '21:00', endTime: '23:30' }
    expect(validateAvailability(tonight, lateEvening, zone)).toEqual({})
    expect(validateAvailability(earlierTonight, lateEvening, zone)).toEqual({ startTime: 'availability.startTime.past' })
    expect(validateAvailability(tonight, lateEvening, 'UTC')).toEqual({ date: 'availability.date.past' })
  })
})
