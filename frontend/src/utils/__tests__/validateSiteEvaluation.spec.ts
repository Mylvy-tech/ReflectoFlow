import { describe, expect, it } from 'vitest'
import { toLocalInputValue, validateSiteEvaluation } from '../validateSiteEvaluation'

const now = new Date('2026-12-08T14:00:00Z')

describe('validateSiteEvaluation', () => {
  it('accepts a Subcontractor and a future date', () => {
    expect(validateSiteEvaluation({ subcontractorId: '7', startsAt: '2026-12-09T09:00' }, now)).toEqual({})
  })

  it('asks for both fields when they are empty', () => {
    expect(validateSiteEvaluation({ subcontractorId: '', startsAt: '' }, now)).toEqual({
      subcontractorId: 'siteEvaluation.subcontractorId.required',
      startsAt: 'siteEvaluation.startsAt.required',
    })
  })

  it('refuses a date that is not a date', () => {
    expect(validateSiteEvaluation({ subcontractorId: '7', startsAt: 'tomorrow' }, now)).toEqual({
      startsAt: 'siteEvaluation.startsAt.required',
    })
  })

  it('refuses a date in the past or right now', () => {
    const past = { subcontractorId: '7', startsAt: '2026-12-07T09:00' }
    expect(validateSiteEvaluation(past, now)).toEqual({ startsAt: 'siteEvaluation.startsAt.past' })
    expect(validateSiteEvaluation({ subcontractorId: '7', startsAt: now.toISOString() }, now)).toEqual({
      startsAt: 'siteEvaluation.startsAt.past',
    })
  })
})

describe('toLocalInputValue', () => {
  it('writes the local date and time the way a datetime-local field expects it', () => {
    const value = toLocalInputValue(new Date(2026, 11, 9, 9, 30))

    expect(value).toBe('2026-12-09T09:30')
  })
})
