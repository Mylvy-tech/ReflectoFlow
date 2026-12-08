import type { SubcontractorContact, SubcontractorFieldErrors } from '@/types/subcontractor'

const EMAIL_ATOM = "[a-z0-9!#$%&'*+/=?^_{}|~\\x60-]+"
const DOMAIN_LABEL = '[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?'
const EMAIL_PATTERN = new RegExp(
  '^(?=[^@]{1,64}@)' + EMAIL_ATOM + '(?:\\.' + EMAIL_ATOM + ')*@' +
  '(?:' + DOMAIN_LABEL + '\\.)+' + DOMAIN_LABEL + '$',
)

export function normalizeSubcontractor(contact: SubcontractorContact): SubcontractorContact {
  return {
    fullName: contact.fullName.trim(),
    email: contact.email.trim().toLowerCase(),
    phone: contact.phone.trim().replace(/[ ().-]/g, ''),
  }
}

export function validateSubcontractor(contact: SubcontractorContact): SubcontractorFieldErrors {
  const errors: SubcontractorFieldErrors = {}
  if (!contact.fullName) {
    errors.fullName = 'subcontractor.fullName.required'
  } else if (contact.fullName.length > 120) {
    errors.fullName = 'subcontractor.fullName.tooLong'
  }
  if (contact.email.length > 254 || !EMAIL_PATTERN.test(contact.email)) {
    errors.email = 'subcontractor.email.invalid'
  }
  if (!/^[0-9]{10}$/.test(contact.phone)) {
    errors.phone = 'subcontractor.phone.invalid'
  }
  return errors
}
