import { describe, expect, it } from 'vitest'

import type { QuoteRequestForm } from '@/types/quoteRequest.ts'
import {
  buildPayload,
  FIELD_ORDER,
  normalizePhone,
  validateQuoteRequest,
} from '../validateQuoteRequest'

function validForm(): QuoteRequestForm {
  return {
    name: 'Marie Tremblay',
    email: 'marie@example.com',
    phone: '5145551234',
    street: '123 Rue Principale',
    city: 'Chambly',
    province: 'QC',
    postalCode: 'J3L 1A1',
    projectType: 'RESIDENTIAL',
    requestedWindowCount: '6',
    mainObjective: '',
    desiredFilm: '',
    privacyImportance: '',
    projectDescription: '',
  }
}

function emptyForm(): QuoteRequestForm {
  return {
    name: '',
    email: '',
    phone: '',
    street: '',
    city: '',
    province: '',
    postalCode: '',
    projectType: '',
    requestedWindowCount: '',
    mainObjective: '',
    desiredFilm: '',
    privacyImportance: '',
    projectDescription: '',
  }
}

describe('validateQuoteRequest', () => {
  it('accepts a form with every required field', () => {
    expect(validateQuoteRequest(validForm())).toEqual({})
  })

  it('accepts a form with every optional field', () => {
    const form = validForm()
    form.mainObjective = 'PRIVACY'
    form.desiredFilm = 'Frosted'
    form.privacyImportance = '5'
    form.projectDescription = 'Street-facing windows'

    expect(validateQuoteRequest(form)).toEqual({})
  })

  it('reports every empty required field, and no optional field', () => {
    const errors = validateQuoteRequest(emptyForm())

    expect(Object.keys(errors).sort()).toEqual(
      [
        'name',
        'email',
        'phone',
        'street',
        'city',
        'province',
        'postalCode',
        'projectType',
        'requestedWindowCount',
      ].sort(),
    )
    expect(errors['name']).toBe('validation.name.required')
    expect(errors['projectType']).toBe('validation.projectType.required')
  })

  it('treats a field with only spaces as empty', () => {
    const form = validForm()
    form.name = '    '

    expect(validateQuoteRequest(form)).toEqual({ name: 'validation.name.required' })
  })

  it.each(['abc', 'marie@', 'marie@example', '@example.com', 'ma rie@example.com'])(
    'rejects the email "%s"',
    (email) => {
      const form = validForm()
      form.email = email

      expect(validateQuoteRequest(form)).toEqual({ email: 'validation.email.invalid' })
    },
  )

  it.each(['12345', '51455512345', 'abcdefghij'])(
    'rejects the phone number "%s", which does not have 10 digits',
    (phone) => {
      const form = validForm()
      form.phone = phone

      expect(validateQuoteRequest(form)).toEqual({ phone: 'validation.phone.invalid' })
    },
  )

  it.each(['514-555-1234', '(514) 555-1234', '514 555 1234', '514.555.1234'])(
    'accepts the phone number "%s"',
    (phone) => {
      const form = validForm()
      form.phone = phone

      expect(validateQuoteRequest(form)).toEqual({})
    },
  )

  it('rejects a postal code without a valid format', () => {
    const form = validForm()
    form.postalCode = '12345'

    expect(validateQuoteRequest(form)).toEqual({ postalCode: 'validation.postalCode.invalid' })
  })

  it.each(['J3L 1A1', 'J3L1A1', 'j3l-1a1'])('accepts the postal code "%s"', (postalCode) => {
    const form = validForm()
    form.postalCode = postalCode

    expect(validateQuoteRequest(form)).toEqual({})
  })

  it.each(['0', '-3', '1.5', 'six'])('rejects "%s" as a number of windows', (windows) => {
    const form = validForm()
    form.requestedWindowCount = windows

    expect(validateQuoteRequest(form)).toEqual({
      requestedWindowCount: 'validation.requestedWindowCount.min',
    })
  })

  it('accepts one window', () => {
    const form = validForm()
    form.requestedWindowCount = '1'

    expect(validateQuoteRequest(form)).toEqual({})
  })

  it('rejects texts that are too long', () => {
    const form = validForm()
    form.name = 'x'.repeat(101)
    form.street = 'x'.repeat(256)
    form.city = 'x'.repeat(101)
    form.desiredFilm = 'x'.repeat(101)
    form.projectDescription = 'x'.repeat(2001)

    expect(validateQuoteRequest(form)).toEqual({
      name: 'validation.name.tooLong',
      street: 'validation.street.tooLong',
      city: 'validation.city.tooLong',
      desiredFilm: 'validation.desiredFilm.tooLong',
      projectDescription: 'validation.projectDescription.tooLong',
    })
  })

  it('rejects a privacy importance outside 1 to 5, only when one is given', () => {
    const form = validForm()
    form.privacyImportance = '6'
    expect(validateQuoteRequest(form)).toEqual({
      privacyImportance: 'validation.privacyImportance.range',
    })

    form.privacyImportance = '0'
    expect(validateQuoteRequest(form)).toEqual({
      privacyImportance: 'validation.privacyImportance.range',
    })

    form.privacyImportance = ''
    expect(validateQuoteRequest(form)).toEqual({})
  })

  it('lists the fields in the order of the page', () => {
    expect(FIELD_ORDER[0]).toBe('name')
    expect(FIELD_ORDER).toContain('requestedWindowCount')
  })
})

describe('normalizePhone', () => {
  it('keeps only the digits of a formatted number', () => {
    expect(normalizePhone('(514) 555-1234')).toBe('5145551234')
  })
})

describe('buildPayload', () => {
  it('builds the payload and leaves out the empty optional fields', () => {
    expect(buildPayload(validForm())).toEqual({
      name: 'Marie Tremblay',
      email: 'marie@example.com',
      phone: '5145551234',
      street: '123 Rue Principale',
      city: 'Chambly',
      province: 'QC',
      postalCode: 'J3L 1A1',
      projectType: 'RESIDENTIAL',
      requestedWindowCount: 6,
    })
  })

  it('trims the texts, cleans the phone and writes the postal code in capitals', () => {
    const form = validForm()
    form.name = '  Marie Tremblay  '
    form.phone = '514-555-1234'
    form.postalCode = ' j3l 1a1 '
    form.requestedWindowCount = ' 6 '

    const payload = buildPayload(form)

    expect(payload.name).toBe('Marie Tremblay')
    expect(payload.phone).toBe('5145551234')
    expect(payload.postalCode).toBe('J3L 1A1')
    expect(payload.requestedWindowCount).toBe(6)
  })

  it('includes the optional fields that were filled in', () => {
    const form = validForm()
    form.mainObjective = 'PRIVACY'
    form.desiredFilm = ' Frosted '
    form.privacyImportance = '4'
    form.projectDescription = ' Street-facing windows '

    const payload = buildPayload(form)

    expect(payload.mainObjective).toBe('PRIVACY')
    expect(payload.desiredFilm).toBe('Frosted')
    expect(payload.privacyImportance).toBe(4)
    expect(payload.projectDescription).toBe('Street-facing windows')
  })
})
