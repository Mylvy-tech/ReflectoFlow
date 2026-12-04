import type { QuoteRequestForm, QuoteRequestPayload } from '@/types/quoteRequest'

// The fields in the order they appear on the page. The first one in error gets the focus.
export const FIELD_ORDER = [
  'name',
  'email',
  'phone',
  'street',
  'city',
  'province',
  'postalCode',
  'projectType',
  'requestedWindowCount',
  'mainObjective',
  'desiredFilm',
  'privacyImportance',
  'projectDescription',
]

const EMAIL = /^[^@\s]+@[^@\s]+\.[^@\s]+$/
const PHONE = /^\d{10}$/
const POSTAL_CODE = /^[A-Za-z]\d[A-Za-z][ -]?\d[A-Za-z]\d$/

// "514-555-1234" and "(514) 555 1234" are fine: only the 10 digits count
export function normalizePhone(phone: string): string {
  return phone.replace(/[\s().-]/g, '')
}

export function validateQuoteRequest(form: QuoteRequestForm): Record<string, string> {
  const errors: Record<string, string> = {}

  // Required text, not too long
  function checkText(field: string, value: string, maxLength: number) {
    if (value.trim() === '') {
      errors[field] = `validation.${field}.required`
    } else if (value.trim().length > maxLength) {
      errors[field] = `validation.${field}.tooLong`
    }
  }

  // Required text with a format
  function checkFormat(field: string, value: string, format: RegExp, maxLength: number) {
    if (value.trim() === '') {
      errors[field] = `validation.${field}.required`
    } else if (value.trim().length > maxLength || !format.test(value.trim())) {
      errors[field] = `validation.${field}.invalid`
    }
  }

  checkText('name', form.name, 100)
  checkFormat('email', form.email, EMAIL, 254)
  if (form.phone.trim() === '') {
    errors['phone'] = 'validation.phone.required'
  } else if (!PHONE.test(normalizePhone(form.phone.trim()))) {
    errors['phone'] = 'validation.phone.invalid'
  }

  checkText('street', form.street, 255)
  checkText('city', form.city, 100)
  checkText('province', form.province, 50)
  checkFormat('postalCode', form.postalCode, POSTAL_CODE, 10)

  if (form.projectType === '') {
    errors['projectType'] = 'validation.projectType.required'
  }

  const windows = form.requestedWindowCount.trim()
  if (windows === '') {
    errors['requestedWindowCount'] = 'validation.requestedWindowCount.required'
  } else if (!/^\d+$/.test(windows) || Number(windows) < 1) {
    errors['requestedWindowCount'] = 'validation.requestedWindowCount.min'
  }

  // Optional fields: only checked when they are filled in
  if (form.desiredFilm.trim().length > 100) {
    errors['desiredFilm'] = 'validation.desiredFilm.tooLong'
  }
  if (form.projectDescription.trim().length > 2000) {
    errors['projectDescription'] = 'validation.projectDescription.tooLong'
  }
  if (form.privacyImportance !== '') {
    const importance = Number(form.privacyImportance)
    if (!Number.isInteger(importance) || importance < 1 || importance > 5) {
      errors['privacyImportance'] = 'validation.privacyImportance.range'
    }
  }

  return errors
}

// Empty optional fields are left out.
export function buildPayload(form: QuoteRequestForm): QuoteRequestPayload {
  const payload: QuoteRequestPayload = {
    name: form.name.trim(),
    email: form.email.trim(),
    phone: normalizePhone(form.phone.trim()),
    street: form.street.trim(),
    city: form.city.trim(),
    province: form.province.trim(),
    postalCode: form.postalCode.trim().toUpperCase(),
    projectType: form.projectType,
    requestedWindowCount: Number(form.requestedWindowCount.trim()),
  }

  if (form.mainObjective !== '') {
    payload.mainObjective = form.mainObjective
  }
  if (form.desiredFilm.trim() !== '') {
    payload.desiredFilm = form.desiredFilm.trim()
  }
  if (form.privacyImportance !== '') {
    payload.privacyImportance = Number(form.privacyImportance)
  }
  if (form.projectDescription.trim() !== '') {
    payload.projectDescription = form.projectDescription.trim()
  }

  return payload
}